package com.duycamel.penword

import android.os.SystemClock
import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import java.util.concurrent.Executors

/**
 * Track one blue marker on a neutral desk. Coordinates cover the upright
 * analysis crop, excluding any letterboxing in the preview. They represent the
 * marker centre, not pen pressure or the true tip position.
 */
class PenCamera(
    private val activity: ComponentActivity,
    private val preview: PreviewView,
    private val onPoint: (x: Float, y: Float, tMs: Long) -> Unit,
    private val onLost: () -> Unit,
    private val onError: (String) -> Unit
) : DefaultLifecycleObserver {
    private val main = ContextCompat.getMainExecutor(activity)
    private var active: Session? = null
    /** Width / height of the current upright crop. Read during onPoint. */
    var aspectRatio: Float = 1f
        private set

    // Invalidate frames straddling a press or release, without assuming the
    // camera sensor and MotionEvent timestamps share a clock.
    @Volatile private var contact = Any()

    @MainThread
    fun markContactChange() {
        contact = Any()
    }

    private class Session {
        val worker = Executors.newSingleThreadExecutor()
        val display = Preview.Builder().build()
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .build()
        var provider: ProcessCameraProvider? = null
        var state: LiveData<CameraState>? = null
        var observer: Observer<CameraState>? = null
        var lastMs = -1L
        var latest: Pair<Float, Float>? = null
        var latestAt = 0L
        var calibration: DeskCalibration? = null
        var dialog: AlertDialog? = null
    }

    /** Caller obtains CAMERA permission before starting. */
    @MainThread
    fun start() {
        if (active != null || activity.isDestroyed || activity.isFinishing) return
        val session = Session()
        active = session
        activity.lifecycle.addObserver(this)
        preview.scaleType = PreviewView.ScaleType.FIT_CENTER
        val future = try {
            ProcessCameraProvider.getInstance(activity)
        } catch (e: Exception) {
            fail(session, e)
            return
        }
        future.addListener({
            if (active !== session) return@addListener
            try {
                val provider = future.get()
                session.provider = provider
                session.display.setSurfaceProvider(preview.surfaceProvider)
                val detector = BlueMarker()
                session.analysis.setAnalyzer(session.worker) { frame ->
                    try {
                        val frameContact = contact
                        val startedAt = SystemClock.elapsedRealtime()
                        val crop = frame.cropRect
                        val width = crop.width()
                        val height = crop.height()
                        val rotation = frame.imageInfo.rotationDegrees
                        val planes = frame.planes
                        val point = detector.locate(
                            planes[1].chroma(), planes[2].chroma(),
                            crop.left, crop.top, width, height, rotation
                        )
                        val time = frame.imageInfo.timestamp / 1_000_000L
                        main.execute {
                            if (active === session && frameContact === contact &&
                                activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                            ) {
                                session.latest = point
                                session.latestAt = startedAt
                                val desk = session.calibration
                                val mapped = if (point == null || desk == null) point
                                    else desk.map(point.first, point.second)
                                if (mapped == null) {
                                    onLost()
                                } else {
                                    val t = if (time > 0L) time else SystemClock.elapsedRealtime()
                                    session.lastMs = maxOf(session.lastMs + 1L, t)
                                    aspectRatio = desk?.aspectRatio ?: if (rotation == 90 || rotation == 270)
                                        height.toFloat() / width else width.toFloat() / height
                                    onPoint(mapped.first, mapped.second, session.lastMs)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        main.execute { fail(session, e) }
                    } finally {
                        frame.close()
                    }
                }
                val camera = provider.bindToLifecycle(
                    activity, CameraSelector.DEFAULT_BACK_CAMERA,
                    session.display, session.analysis
                )
                val watcher = Observer<CameraState> { state ->
                    val error = state.error
                    if (error != null && active === session) {
                        fail(session, IllegalStateException("Mã lỗi ${error.code}"))
                    }
                }
                session.state = camera.cameraInfo.cameraState
                session.observer = watcher
                session.state?.observe(activity, watcher)
            } catch (e: Exception) {
                fail(session, e)
            }
        }, main)
    }

    /** Caller permits calibration only between lines, with no contact. */
    @MainThread
    fun configureDesk() {
        val session = active ?: return
        if (session.dialog != null) return
        val corners = mutableListOf<Pair<Float, Float>>()
        val names = listOf("trái trên", "phải trên", "phải dưới", "trái dưới")
        val dimensions = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        fun field(label: String) = EditText(activity).apply {
            hint = label
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            dimensions.addView(this)
        }
        val width = field("Chiều rộng (mm)")
        val height = field("Chiều cao (mm)")
        fun prompt() = "Đặt vòng xanh ở góc ${names[corners.size]} rồi bấm Ghi góc. " +
            "Giữ điện thoại cố định. Chỉ áp dụng cho lần bật camera này."
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Căn mặt bàn")
            .setMessage(prompt())
            .setView(dimensions)
            .setPositiveButton("Ghi góc", null)
            .setNegativeButton("Hủy", null)
            .setNeutralButton("Bỏ căn") { _, _ -> session.calibration = null }
            .setOnDismissListener { session.dialog = null }
            .show()
        session.dialog = dialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            fun EditText.mm() = text.toString().replace(',', '.').toFloatOrNull() ?: 0f
            val w = width.mm()
            val h = height.mm()
            val point = session.latest
            when {
                w <= 0f || h <= 0f || !w.isFinite() || !h.isFinite() ->
                    dialog.setMessage("Nhập hai kích thước dương theo mm. " + prompt())
                point == null || SystemClock.elapsedRealtime() - session.latestAt > 250 ->
                    dialog.setMessage("Chưa thấy vòng xanh. " + prompt())
                else -> {
                    corners.add(point)
                    session.latest = null
                    if (corners.size < 4) {
                        dialog.setMessage(prompt())
                    } else {
                        val result = DeskCalibration.from(corners, w, h)
                        if (result == null) {
                            corners.clear()
                            dialog.setMessage("Các góc không hợp lệ. " + prompt())
                        } else {
                            session.calibration = result
                            dialog.dismiss()
                            Toast.makeText(activity, "Đã căn mặt bàn.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun fail(session: Session, error: Exception) {
        if (active !== session) return
        close()
        onError("Không thể xử lý camera sau. " + (error.message ?: error.javaClass.simpleName))
    }

    @MainThread
    fun close() {
        val session = active ?: return
        active = null
        activity.lifecycle.removeObserver(this)
        try {
            session.dialog?.dismiss()
            session.observer?.let { session.state?.removeObserver(it) }
            session.analysis.clearAnalyzer()
            session.provider?.unbind(session.display, session.analysis)
        } finally {
            session.worker.shutdown()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        active?.dialog?.dismiss()
        if (active != null) onLost()
    }

    override fun onDestroy(owner: LifecycleOwner) = close()
}

private fun ImageProxy.PlaneProxy.chroma() = ChromaPlane(buffer, rowStride, pixelStride)
