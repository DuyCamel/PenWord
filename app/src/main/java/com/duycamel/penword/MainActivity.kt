package com.duycamel.penword

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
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
    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) switchCamera(true) else report("Chưa được cấp quyền camera. Bạn vẫn có thể viết trên màn hình.")
    }
    private val export = registerForActivityResult(ActivityResultContracts.CreateDocument(
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) { uri ->
        if (uri != null) {
            val text = editor.text.toString()
            io.execute {
                val result = runCatching {
                    checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { Docx.write(it, text) }
                }
                runOnUiThread {
                    report(if (result.isSuccess) "Đã lưu tệp Word." else "Lỗi lưu tệp. Bản nháp vẫn còn.")
                }
            }
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun report(message: String) {
        if (!isDestroyed) status.text = message
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("notes", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xfff1f5f5.toInt())
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val edge = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(edge.left + dp(14), edge.top, edge.right + dp(14), edge.bottom)
            insets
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
        root.addView(TextView(this).apply {
            text = "PenWord   /   Bản nháp"
            textSize = 21f
            setTextColor(0xff103e48.toInt())
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(10), 0, dp(6))
        })
        editor = EditText(this).apply {
            gravity = Gravity.TOP
            hint = "Viết bên dưới hoặc nhập bài ở đây…"
            setText(prefs.getString("draft", ""))
            doAfterTextChanged { prefs.edit().putString("draft", it.toString()).apply() }
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        row().apply {
            action("Tải tiếng Việt") { prepare(true) }
            action("Xuất Word") {
                if (busy || holding) report("Hãy đợi thao tác hiện tại hoàn tất rồi xuất Word.")
                else if (editor.text.isBlank()) report("Chưa có văn bản để xuất.")
                else export.launch("PenWord.docx")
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
        pad = Pad(this)
        val area = row()
        area.layoutParams = LinearLayout.LayoutParams(-1, 0, 1.6f)
        area.addView(preview, LinearLayout.LayoutParams(0, -1, 1f))
        area.addView(pad, LinearLayout.LayoutParams(0, -1, 1f))
        row().apply {
            toggle = action("Bật camera") {
                if (busy || holding) return@action
                if (usingCamera) switchCamera(false)
                else if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                    switchCamera(true)
                else askCamera.launch(Manifest.permission.CAMERA)
            }
            hold = action("Giữ để viết") {}.apply {
                isEnabled = false
                setOnTouchListener { v, e ->
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> if (usingCamera && !busy) {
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
        row().apply {
            action("Bỏ nét cuối") {
                if (!busy && !holding) {
                    pad.undo()
                    if (!usingCamera && pad.cameraMode && pad.lines.isEmpty()) showCamera(false)
                }
            }
            action("Chốt dòng") { commitLine() }
        }
        setContentView(root)
        camera = PenCamera(this, preview, { x, y, t ->
            if (usingCamera && holding && !busy) pad.fromCamera(x, y, t)
        }, { if (usingCamera) pad.end() }, { reason ->
            release()
            usingCamera = false
            hold.isEnabled = false
            if (pad.lines.isEmpty()) {
                showCamera(false)
                report(reason)
            } else {
                // Keep the camera coordinate system and all unfinished strokes.
                toggle.text = "Thử lại camera"
                report("Camera bị ngắt. Có thể thử lại hoặc chốt các nét đang có.")
            }
        })
        prepare(false)
    }

    private fun release() {
        holding = false
        hold.isPressed = false
        pad.end()
    }

    private fun switchCamera(enable: Boolean) {
        if (busy) return
        if (pad.lines.isNotEmpty() && pad.cameraMode != enable) {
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
        toggle.text = if (enable) "Tắt camera" else "Bật camera"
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

    private fun commitLine() {
        if (busy || holding) return
        release()
        if (preparing) return report("Đang chuẩn bị mô hình tiếng Việt. Các nét vẫn còn.")
        if (!ready) return report("Chọn Tải tiếng Việt khi có mạng trước lần viết đầu tiên.")
        if (pad.lines.isEmpty()) return report("Chưa có nét viết.")
        busy = true
        pad.locked = true
        report("Đang nhận dạng…")
        model.recognize(pad.lines.map { it.toList() }) { value, error ->
            busy = false
            pad.locked = false
            if (!isDestroyed && !value.isNullOrBlank()) {
                if (editor.text.isNotEmpty() && !editor.text.endsWith("\n")) editor.append("\n")
                editor.append(value)
                pad.clear()
                if (!usingCamera && pad.cameraMode) showCamera(false)
                report("Đã thêm dòng. Chạm vào văn bản để sửa.")
            } else report(error ?: "Chưa đọc được dòng này. Các nét vẫn còn.")
        }
    }

    override fun onPause() {
        release()
        super.onPause()
    }

    override fun onDestroy() {
        camera.close()
        model.close()
        io.shutdown()
        super.onDestroy()
    }
}

private class Pad(context: Context) : View(context) {
    val lines = mutableListOf<MutableList<InkPoint>>()
    // Store strokes in a single coordinate space even if the keyboard or
    // status message changes the available view size during a line.
    private var inkWidth = 0f
    private var inkHeight = 0f
    private var active = false
    var cameraMode = false
    var locked = false
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.5f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        color = 0xff123f60.toInt()
    }

    init {
        setBackgroundColor(Color.WHITE)
        contentDescription = "Vùng nét viết"
    }

    fun end() { active = false }
    fun undo() { end(); if (lines.isNotEmpty()) lines.removeAt(lines.lastIndex); invalidate() }
    fun clear() { end(); lines.clear(); invalidate() }
    private fun point(x: Float, y: Float, t: Long) {
        if (!active) lines.add(mutableListOf())
        active = true
        lines.last().add(InkPoint(x, y, t))
        invalidate()
    }
    fun fromCamera(x: Float, y: Float, t: Long) {
        if (locked || !cameraMode) return
        inkWidth = 300f
        inkHeight = 400f
        point(x * inkWidth, y * inkHeight, t)
    }
    private fun fit() = minOf(width / inkWidth, height / inkHeight)
    private fun touch(x: Float, y: Float, t: Long, finalPoint: Boolean = false) {
        if (lines.isEmpty()) {
            inkWidth = width.toFloat()
            inkHeight = height.toFloat()
        }
        val scale = fit()
        if (scale <= 0f || !scale.isFinite()) return
        val px = (x - width / 2f) / scale + inkWidth / 2f
        val py = (y - height / 2f) / scale + inkHeight / 2f
        val ix = px.coerceIn(0f, inkWidth)
        val iy = py.coerceIn(0f, inkHeight)
        if (finalPoint && active) {
            val previous = lines.last().last()
            if (ix == previous.x && iy == previous.y) return
        }
        point(ix, iy, t)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (cameraMode || locked || width <= 0 || height <= 0) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { end(); touch(e.x, e.y, e.eventTime) }
            MotionEvent.ACTION_MOVE -> if (active) {
                for (i in 0 until e.historySize)
                    touch(e.getHistoricalX(i), e.getHistoricalY(i), e.getHistoricalEventTime(i))
                touch(e.x, e.y, e.eventTime)
            }
            MotionEvent.ACTION_POINTER_DOWN -> end()
            MotionEvent.ACTION_UP -> {
                if (active) touch(e.x, e.y, e.eventTime, finalPoint = true)
                end()
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> end()
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (lines.isEmpty() || width <= 0 || height <= 0) return
        val scale = fit()
        val saved = canvas.save()
        canvas.translate((width - inkWidth * scale) / 2f, (height - inkHeight * scale) / 2f)
        canvas.scale(scale, scale)
        pen.strokeWidth = 2.5f * resources.displayMetrics.density / scale
        for (stroke in lines) {
            val first = stroke.first()
            canvas.drawPoint(first.x, first.y, pen)
            for (i in 1 until stroke.size) {
                val a = stroke[i - 1]
                val b = stroke[i]
                canvas.drawLine(a.x, a.y, b.x, b.y, pen)
            }
        }
        canvas.restoreToCount(saved)
    }
}
