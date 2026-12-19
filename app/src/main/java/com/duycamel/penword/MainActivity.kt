package com.duycamel.penword

import android.Manifest
import android.app.AlertDialog
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doOnTextChanged
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var pad: Pad
    private lateinit var editor: EditText
    private lateinit var status: TextView
    private lateinit var preview: PreviewView
    private lateinit var camera: PenCamera
    private lateinit var hold: Button
    private lateinit var toggle: Button
    private val model by lazy { VietInk() }
    private val io = Executors.newSingleThreadExecutor()
    private var usingCamera = false
    private var holding = false
    private var busy = false
    private var preparing = false
    private var ready = false
    private companion object {
        // Shared across Activity recreation, with no references to Activity instances.
        var notebooks: NotebookSession? = null
    }
    private lateinit var session: NotebookSession
    private lateinit var heading: Button
    private lateinit var book: Notebook
    private var owner = 0L
    private var previous: Notebook? = null
    private var revision = 0L
    private var rendering = false
    private var unsaved = false
    private var deferredExport: Uri? = null
    private var deferredCamera = false
    private val live get() = !isDestroyed && !isFinishing && session.current(owner)
    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!it) report("Chưa được cấp quyền camera. Có thể dùng cảm ứng cho dòng mới.")
        else if (::book.isInitialized) switchCamera(true)
        else deferredCamera = true
    }
    private val export = registerForActivityResult(ActivityResultContracts.CreateDocument(
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) { uri ->
        if (uri == null) report("Đã hủy xuất Word. Bài vẫn còn.")
        else if (uri.scheme != "content") report("Nơi lưu không hợp lệ. Bài vẫn còn.")
        else if (!::book.isInitialized) deferredExport = uri
        else writeDocument(uri)
    }

    private fun writeDocument(uri: Uri) {
        val lesson = book.current
        io.execute {
            val result = runCatching {
                checkNotNull(contentResolver.openOutputStream(uri, "wt")).use {
                    Docx.write(it, lesson.text, lesson.subject, lesson.title, lesson.date)
                }
            }
            runOnUiThread {
                if (live) report(if (result.isSuccess) "Đã lưu tệp Word." else "Lỗi lưu tệp. Bản nháp vẫn còn.")
            }
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun report(message: String) {
        if (live) status.text = if (unsaved) getString(R.string.save_error, message) else message
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        busy = true
        session = notebooks ?: NotebookSession(NotebookStore(filesDir), Executors.newSingleThreadExecutor())
            .also { notebooks = it }
        owner = session.attach()
        val prefs = getSharedPreferences("notes", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            setBackgroundColor(0xfff1f5f5.toInt())
        }
        fun row(): LinearLayout = LinearLayout(this).also { root.addView(it, -1, -2) }
        fun LinearLayout.action(label: String, runAction: () -> Unit): Button {
            val b = Button(this@MainActivity).apply {
                text = label
                isAllCaps = false
                textSize = 14f
                setOnClickListener { runAction() }
            }
            addView(b, LinearLayout.LayoutParams(0, -2, 1f))
            return b
        }
        heading = Button(this).apply {
            setText(R.string.opening_lesson)
            isAllCaps = false
            isEnabled = false
            maxLines = 1
            setTextColor(0xff103e48.toInt())
            setOnClickListener { menu() }
        }
        root.addView(heading, -1, -2)
        editor = EditText(this).apply {
            gravity = Gravity.TOP
            imeOptions = imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            isEnabled = false
            hint = "Viết bên dưới hoặc nhập bài ở đây…"
            doOnTextChanged { value, start, removed, added ->
                if (!rendering && live && ::book.isInitialized) {
                    val updated = book.current.edit(value.toString(), start, removed, added)
                    changed(book.update(updated))
                }
            }
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        val exportRow = row().apply {
            action("Tải tiếng Việt") { prepare(true) }
            action("Xuất Word") {
                if (busy || holding) report("Hãy đợi thao tác hiện tại hoàn tất rồi xuất Word.")
                else if (editor.text.isBlank()) report("Chưa có văn bản để xuất.")
                else try {
                    export.launch("PenWord.docx")
                } catch (_: Exception) {
                    report("Không mở được trình chọn tệp. Bản nháp vẫn còn.")
                }
            }
        }
        status = TextView(this).apply {
            minLines = 2
            textSize = 14f
            setTextColor(0xff175969.toInt())
        }
        root.addView(status, -1, -2)
        preview = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
            visibility = View.GONE
        }
        pad = Pad(this) {
            if (session.current(owner) && ::book.isInitialized) {
                changed(book.update(book.current.copy(pending = pad.snapshot())))
            }
        }
        pad.locked = true
        val area = row()
        area.layoutParams = LinearLayout.LayoutParams(-1, 0, 1.6f)
        area.addView(preview, LinearLayout.LayoutParams(0, -1, 1f))
        area.addView(pad, LinearLayout.LayoutParams(0, -1, 1f))
        val cameraRow = row().apply {
            toggle = action(getString(R.string.enable_camera)) {
                if (busy || holding) return@action
                if (usingCamera) switchCamera(false)
                else if (pad.lines.isNotEmpty()) report("Hãy chốt dòng hoặc bỏ hết nét trước khi mở camera mới.")
                else if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                    switchCamera(true)
                else askCamera.launch(Manifest.permission.CAMERA)
            }
            hold = action("Giữ để viết") {}.apply {
                isEnabled = false
                setOnTouchListener { v, e ->
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> if (usingCamera && !busy) {
                            camera.markContactChange()
                            holding = true
                            v.isPressed = true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            release()
                            if (e.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                        }
                    }
                    true
                }
            }
        }
        val inkRow = row().apply {
            action("Bỏ nét cuối") {
                if (!busy && !holding) {
                    pad.undo()
                    if (!usingCamera && pad.cameraMode && pad.lines.isEmpty()) showCamera(false)
                }
            }
            action("Chốt dòng") { commitLine() }
        }
        // Leave the editor room on small phones while typing. Closing the keyboard
        // restores the same pad and camera, without discarding unfinished strokes.
        val writingViews = listOf(exportRow, area, cameraRow, inkRow)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val edge = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            val typing = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (typing && (holding || pad.active)) release()
            for (view in writingViews) view.visibility = if (typing) View.GONE else View.VISIBLE
            v.setPadding(edge.left + dp(14), edge.top, edge.right + dp(14), edge.bottom)
            insets
        }
        setContentView(root)
        camera = PenCamera(this, preview, { x, y, t ->
            if (usingCamera && holding && !busy) pad.fromCamera(x, y, t, camera.aspectRatio)
        }, {
            if (usingCamera && holding && pad.active) {
                pad.end()
                report("Mất dấu. Đã ngắt nét, hãy đưa dấu xanh vào khung.")
            }
        }, { reason ->
            release()
            usingCamera = false
            hold.isEnabled = false
            if (pad.lines.isEmpty()) {
                showCamera(false)
                report(reason)
            } else {
                // Keep the camera coordinate system and all unfinished strokes.
                toggle.setText(R.string.retry_camera)
                preview.visibility = View.GONE
                report("Camera bị ngắt. Hãy chốt hoặc bỏ các nét trước khi mở lại.")
            }
        })
        session.open(owner, { prefs.getString("draft", "").orEmpty() }) { loaded, dirty ->
            runOnUiThread {
                if (!live) return@runOnUiThread
                if (loaded == null) {
                    report("Không đọc được kho bài. Đã giữ nguyên dữ liệu, hãy thử mở lại.")
                    return@runOnUiThread
                }
                unsaved = dirty
                render(loaded)
                deferredExport?.let { writeDocument(it) }
                deferredExport = null
                if (deferredCamera && checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    switchCamera(true)
                }
                deferredCamera = false
                prepare(false)
            }
        }
    }

    private fun release() {
        camera.markContactChange()
        holding = false
        hold.isPressed = false
        pad.end()
    }

    private fun switchCamera(enable: Boolean) {
        if (busy) return
        if (pad.lines.isNotEmpty() && (enable || pad.cameraMode)) {
            report("Chốt dòng hoặc bỏ hết nét trước khi đổi chế độ.")
            return
        }
        release()
        showCamera(enable)
        if (enable) {
            report("Đưa dấu xanh lam vào khung. Giữ nút khi chạm bàn, thả khi nhấc bút.")
            camera.start()
        } else {
            camera.close()
            report("Viết trực tiếp lên vùng trắng.")
        }
    }

    private fun showCamera(enable: Boolean) {
        usingCamera = enable
        pad.cameraMode = enable
        hold.isEnabled = enable
        toggle.setText(if (enable) R.string.disable_camera else R.string.enable_camera)
        preview.visibility = if (enable) View.VISIBLE else View.GONE
    }

    private fun prepare(download: Boolean) {
        if (busy || holding || preparing) return
        preparing = true
        report(if (download) "Đang tải mô hình…" else "Đang kiểm tra tiếng Việt…")
        model.prepare(download) { ok, message ->
            ready = ok
            preparing = false
            report(message)
        }
    }

    private fun render(value: Notebook) {
        book = value
        revision++
        val lesson = book.current
        rendering = true
        editor.setText(lesson.text)
        editor.setSelection(editor.length())
        rendering = false
        pad.restore(lesson.pending)
        if (!usingCamera) pad.cameraMode = lesson.pending?.camera == true
        heading.text = getString(R.string.lesson_menu, lesson.label())
        lock(false)
    }

    private fun lock(value: Boolean) {
        busy = value
        pad.locked = value
        editor.isEnabled = !value
        heading.isEnabled = !value
    }

    private fun changed(next: Notebook) {
        previous = book
        book = next
        val request = ++revision
        session.save(owner, book, book, commit = false) { ok ->
            runOnUiThread {
                if (!live || request != revision) return@runOnUiThread
                unsaved = !ok
                if (!ok) report("")
                else if (!busy && !preparing && !holding) report("Đã lưu bản nháp trên máy.")
            }
        }
    }

    /** Block edits only while replacing the file. On failure the original pad is untouched. */
    private fun commit(next: Notebook, switching: Boolean = false, erasing: Boolean = false) {
        if (!live || busy || holding) return
        val prior = book
        revision++
        lock(true)
        report("Đang lưu…")
        session.save(owner, prior, next, commit = true) { ok ->
            runOnUiThread {
                if (!live) return@runOnUiThread
                unsaved = !ok
                if (!ok) {
                    lock(false)
                    report("Thay đổi chưa được áp dụng. Bản nháp vẫn còn.")
                    return@runOnUiThread
                }
                if (switching || next.current.pending?.camera == false && usingCamera) {
                    camera.close()
                    showCamera(false)
                }
                previous = if (switching || erasing) null else prior
                render(next)
                report(if (erasing) "Đã xóa đề xuất đo của dòng." else "Đã lưu trên máy.")
            }
        }
    }

    private fun commitLine() {
        if (busy || holding) return
        release()
        if (preparing) return report("Đang chuẩn bị mô hình tiếng Việt. Các nét vẫn còn.")
        if (!ready) return report("Chọn Tải tiếng Việt khi có mạng trước lần viết đầu tiên.")
        val ink = book.current.pending ?: return report("Chưa có nét viết.")
        val request = revision
        busy = true
        report("Đang nhận dạng…")
        model.recognize(ink.strokes) { values, error ->
            if (!live) return@recognize
            busy = false
            if (request != revision || pad.active || !lifecycle.currentState.isAtLeast(
                    androidx.lifecycle.Lifecycle.State.RESUMED)) {
                report("Bài đã thay đổi hoặc tạm dừng. Hãy chốt lại, các nét vẫn còn.")
            } else if (values.isNullOrEmpty()) {
                report(error ?: "Chưa đọc được dòng này. Các nét vẫn còn.")
            } else {
                report("Chọn hoặc sửa đề xuất rồi xác nhận.")
                reviewLine(ink, values, request)
            }
        }
    }

    private fun Lesson.label() = listOf(subject, title.ifBlank { "Bản nháp" }, date)
        .filter { it.isNotBlank() }.joinToString(" · ")

    private fun menu() {
        if (busy || holding) return
        release()
        val actions = listOf(
            "Thư viện bài học" to { library() },
            "Tạo bài mới" to { details(true) },
            "Sửa môn, tiêu đề và ngày" to { details(false) },
            "Xem nét và sửa dòng tại con trỏ" to { editLine() },
            "Căn mặt bàn" to {
                if (usingCamera && !holding && !busy && pad.lines.isEmpty()) camera.configureDesk()
                else report("Hãy bật camera và chốt hoặc bỏ các nét trước khi căn mặt bàn.")
            },
            "Hoàn tác thay đổi gần nhất" to {
                previous?.let { commit(it) } ?: report("Chưa có thay đổi để hoàn tác.")
            },
            "Lưu lại bản nháp" to { changed(book) }
        )
        AlertDialog.Builder(this).setTitle(book.current.label())
            .setItems(actions.map { it.first }.toTypedArray()) { _, i -> actions[i].second() }
            .show()
    }

    private fun library() {
        val labels = book.lessons.mapIndexed { i, lesson -> "${i + 1}. ${lesson.label()}" }
        AlertDialog.Builder(this).setTitle("Chọn bài để tiếp tục")
            .setItems(labels.toTypedArray()) { _, i ->
                if (i != book.active) commit(book.copy(active = i), switching = true)
            }.show()
    }

    private fun LinearLayout.field(label: String, initial: String) = EditText(this@MainActivity).also {
        it.hint = label
        it.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        it.imeOptions = it.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        it.setSingleLine()
        it.filters = arrayOf(android.text.InputFilter { source, start, end, _, _, _ ->
            val part = source.subSequence(start, end).toString()
            if ('\n' in part || '\r' in part) part.replace('\n', ' ').replace('\r', ' ') else null
        })
        it.setText(initial)
        addView(it, -1, -2)
    }

    private fun form() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(6), dp(18), dp(6))
    }

    private fun LinearLayout.scrolling() = ScrollView(this@MainActivity).apply { addView(this@scrolling) }

    private fun details(create: Boolean) {
        val base = if (create) Lesson(
            date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        ) else book.current
        val panel = form()
        val subject = panel.field("Môn học", base.subject)
        val title = panel.field("Tên bài", base.title)
        val date = panel.field("Ngày học", base.date)
        AlertDialog.Builder(this).setTitle(if (create) "Bài mới" else "Thông tin bài")
            .setView(panel.scrolling()).setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val edited = base.copy(subject = subject.text.toString().trim(),
                    title = title.text.toString().trim(), date = date.text.toString().trim())
                commit(if (create) book.add(edited) else book.update(edited), switching = create)
            }.show()
    }

    private fun editLine() {
        val lesson = book.current
        val index = editor.text.take(editor.selectionStart.coerceAtLeast(0)).count { it == '\n' }
        val line = lesson.lines.getOrNull(index) ?: return report("Chọn dòng muốn sửa trong bài.")
        val panel = form()
        if (line.ink == null) panel.addView(TextView(this).apply {
            text = getString(R.string.approved_line, line.original)
        })
        for (source in line.sources) {
            val history = Pad(this).apply { locked = true }
            history.restore(source.ink)
            panel.addView(history, -1, dp(130))
            panel.addView(TextView(this).apply { text = getString(R.string.approved_line, source.original) })
            source.measuredSuggestion?.let { raw ->
                panel.addView(TextView(this).apply { text = getString(R.string.measured_suggestion, raw) })
            }
        }
        val field = panel.field("Nội dung", line.text)
        val builder = AlertDialog.Builder(this).setTitle("Dòng " + (index + 1)).setView(panel.scrolling())
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                commit(book.update(lesson.editLine(index, field.text.toString())))
            }
        if (line.hasMeasurement) builder.setNeutralButton("Xóa đề xuất đo", null)
        val dialog = builder.show()
        if (line.hasMeasurement) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            if (field.text.toString() != line.text) {
                field.error = "Hãy lưu nội dung đang sửa trước khi xóa đề xuất."
                return@setOnClickListener
            }
            AlertDialog.Builder(this)
                .setTitle("Xóa đề xuất đo của dòng " + (index + 1) + "?")
                .setMessage("Xóa tất cả đề xuất đo của dòng, kể cả các phần đã gộp. " +
                    "Vẫn giữ nét, bản đã duyệt và nội dung hiện tại. Thao tác này xóa lịch sử hoàn tác.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa đề xuất") { _, _ ->
                    dialog.dismiss()
                    commit(book.eraseMeasurements(index), erasing = true)
                }.show()
        }
    }

    private fun reviewLine(ink: Drawing, values: List<String>, request: Long) {
        val panel = form()
        val field = panel.field("Nội dung đã sửa", values.first())
        for (candidate in values) {
            panel.addView(Button(this).apply {
                isAllCaps = false
                text = candidate
                setOnClickListener { field.setText(candidate) }
            })
        }
        val consent = CheckBox(this).apply {
            setText(R.string.record_suggestion)
        }
        panel.addView(consent)
        AlertDialog.Builder(this).setTitle("Duyệt dòng nhận dạng").setView(panel.scrolling())
            .setNegativeButton("Giữ nét") { _, _ -> report("Đã giữ các nét để viết tiếp.") }
            .setOnCancelListener { report("Đã giữ các nét để viết tiếp.") }
            .setPositiveButton("Chốt dòng") { _, _ ->
                val text = field.text.toString()
                if (request != revision || text.isBlank()) {
                    report("Chưa chốt dòng. Các nét vẫn còn.")
                } else {
                    val line = LessonLine(text, ink = ink,
                        measuredSuggestion = if (consent.isChecked) values.first() else null)
                    commit(book.update(book.current.append(line)))
                }
            }.show()
    }

    override fun onResume() {
        super.onResume()
        if (usingCamera && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            release()
            camera.close()
            showCamera(false)
            pad.cameraMode = pad.lines.isNotEmpty()
            report("Quyền camera đã bị thu hồi. Hãy chốt các nét còn lại trước khi mở lại camera.")
        }
    }

    override fun onPause() {
        release()
        super.onPause()
    }

    override fun onDestroy() {
        session.detach(owner)
        camera.close()
        model.close()
        io.shutdown()
        super.onDestroy()
    }
}
