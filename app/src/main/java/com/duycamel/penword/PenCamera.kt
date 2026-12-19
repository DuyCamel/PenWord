package com.duycamel.penword

import android.os.SystemClock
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
import java.nio.ByteBuffer
import java.util.concurrent.Executors

/**
 * Track one blue marker on a neutral desk. Coordinates cover the full, upright
 * analysis image, excluding any letterboxing in the preview. They represent the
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
                        val point = detector.locate(frame)
                        val time = frame.imageInfo.timestamp / 1_000_000L
                        main.execute {
                            if (active === session &&
                                activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                            ) {
                                if (point == null) {
                                    onLost()
                                } else {
                                    val t = if (time > 0L) time else SystemClock.elapsedRealtime()
                                    session.lastMs = maxOf(session.lastMs + 1L, t)
                                    onPoint(point.first, point.second, session.lastMs)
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
            session.observer?.let { session.state?.removeObserver(it) }
            session.analysis.clearAnalyzer()
            session.provider?.unbind(session.display, session.analysis)
        } finally {
            session.worker.shutdown()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        if (active != null) onLost()
    }

    override fun onDestroy(owner: LifecycleOwner) = close()
}

/** Single-worker detector. Reuse the binary mask and queue across frames. */
private class BlueMarker {
    private var mask = BooleanArray(0)
    private var queue = IntArray(0)

    fun locate(frame: ImageProxy): Pair<Float, Float>? {
        val crop = frame.cropRect
        val width = crop.width()
        val height = crop.height()
        if (width < 2 || height < 2) return null
        // U and V have one sample per 2x2 luma pixels. Respect device-specific
        // row padding and both planar and interleaved chroma layouts.
        val cols = width / 2
        val rows = height / 2
        val size = cols * rows
        if (mask.size < size) {
            mask = BooleanArray(size)
            queue = IntArray(size)
        }
        val planes = frame.planes
        val u = planes[1]
        val v = planes[2]
        val ub = u.buffer
        val vb = v.buffer
        val us = u.pixelStride
        val vs = v.pixelStride
        val x0 = crop.left / 2
        val y0 = crop.top / 2
        var index = 0
        for (row in 0 until rows) {
            var ui = ub.position() + (y0 + row) * u.rowStride + x0 * us
            var vi = vb.position() + (y0 + row) * v.rowStride + x0 * vs
            for (col in 0 until cols) {
                val cb = unsigned(ub, ui)
                val cr = unsigned(vb, vi)
                mask[index++] = cb >= 150 && cr <= 140 && cb - cr >= 35
                ui += us
                vi += vs
            }
        }

        // Segment components separately. Averaging all blue pixels would put
        // the cursor in empty space between two unrelated blue objects.
        var best = 0
        var cx = 0f
        var cy = 0f
        val maxArea = size / 16
        for (start in 0 until size) {
            if (!mask[start]) continue
            var head = 0
            var tail = enqueue(start, 0)
            var sx = 0L
            var sy = 0L
            while (head < tail) {
                val i = queue[head++]
                val x = i % cols
                val y = i / cols
                sx += x
                sy += y
                if (x > 0) tail = enqueue(i - 1, tail)
                if (x + 1 < cols) tail = enqueue(i + 1, tail)
                if (y > 0) tail = enqueue(i - cols, tail)
                if (y + 1 < rows) tail = enqueue(i + cols, tail)
            }
            if (tail >= 5 && tail <= maxArea && tail > best) {
                best = tail
                cx = (sx.toFloat() / best * 2f + 1f) / width
                cy = (sy.toFloat() / best * 2f + 1f) / height
            }
        }
        if (best == 0) return null
        return when (frame.imageInfo.rotationDegrees) {
            0 -> cx to cy
            90 -> (1f - cy) to cx
            180 -> (1f - cx) to (1f - cy)
            270 -> cy to (1f - cx)
            else -> null
        }
    }

    private fun enqueue(i: Int, tail: Int): Int {
        if (!mask[i]) return tail
        mask[i] = false
        queue[tail] = i
        return tail + 1
    }

    private fun unsigned(buffer: ByteBuffer, offset: Int) = buffer.get(offset).toInt() and 255
}
