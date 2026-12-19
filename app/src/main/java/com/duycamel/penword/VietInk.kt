package com.duycamel.penword

import android.os.Handler
import android.os.Looper
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink

/** One instance per screen. Call close() when the screen is destroyed. */
class VietInk {
    private val main = Handler(Looper.getMainLooper())
    private val model by lazy {
        val id = requireNotNull(DigitalInkRecognitionModelIdentifier.fromLanguageTag("vi"))
        DigitalInkRecognitionModel.builder(id).build()
    }
    private var client: DigitalInkRecognizer? = null
    private var closed = false
    // The SDK may keep a queued download alive after the screen is gone.
    // Its listeners retain only this wrapper. Closing it drops references to the UI.
    private var pendingPrepare: ((Boolean, String) -> Unit)? = null
    private var pendingRecognition: ((List<String>?, String?) -> Unit)? = null
    private var recognitionId = 0
    private val recognitionTimeout = Runnable {
        finishRecognition(null, "Nhận dạng quá lâu. Nét vẫn còn, hãy thử lại.")
    }
    private val timeout = Runnable {
        finishPrepare(false, "Chưa tải xong mô hình. Kiểm tra mạng rồi bấm Tải tiếng Việt lần nữa.")
    }

    private fun finishPrepare(ok: Boolean, message: String) {
        val callback = pendingPrepare ?: return
        pendingPrepare = null
        main.removeCallbacks(timeout)
        callback(ok, message)
    }

    private fun finishRecognition(text: List<String>?, error: String?) {
        val callback = pendingRecognition ?: return
        pendingRecognition = null
        main.removeCallbacks(recognitionTimeout)
        callback(text, error)
    }

    private var generation = 0

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { block() }
    }

    /** Checking the local model never initiates a download. */
    fun prepare(download: Boolean, result: (Boolean, String) -> Unit) = onMain {
        if (closed) return@onMain
        val request = ++generation
        pendingPrepare = result
        main.removeCallbacks(timeout)
        main.postDelayed(timeout, 120_000L)
        fun current() = pendingPrepare != null && request == generation
        fun ready() {
            if (!current()) return
            try {
                if (client == null) {
                    val options = DigitalInkRecognizerOptions.builder(model).build()
                    client = DigitalInkRecognition.getClient(options)
                }
            } catch (_: Exception) {
                finishPrepare(false, "Không mở được bộ nhận dạng tiếng Việt.")
                return
            }
            finishPrepare(true, "Đã sẵn sàng nhận dạng tiếng Việt ngoại tuyến.")
        }
        fun failed() {
            if (current()) finishPrepare(false, "Không tải được mô hình. Kiểm tra kết nối và dung lượng trống.")
        }
        try {
            val manager = RemoteModelManager.getInstance()
            manager.isModelDownloaded(model).addOnCompleteListener { check ->
                if (!current()) return@addOnCompleteListener
                when {
                    !check.isSuccessful -> finishPrepare(false, "Không kiểm tra được mô hình tiếng Việt.")
                    check.result == true -> ready()
                    !download -> finishPrepare(false, "Cần tải mô hình tiếng Việt một lần để dùng ngoại tuyến.")
                    else -> {
                        try {
                            manager.download(model, DownloadConditions.Builder().build())
                                .addOnCompleteListener { task ->
                                    if (task.isSuccessful) ready() else failed()
                                }
                        } catch (_: Exception) {
                            failed()
                        }
                    }
                }
            }
        } catch (_: Exception) {
            finishPrepare(false, "Không khởi tạo được mô hình tiếng Việt.")
        }
    }

    /** Exactly one of the returned arguments contains text or a user-facing error. */
    fun recognize(strokes: List<List<InkPoint>>, result: (List<String>?, String?) -> Unit) = onMain {
        if (closed) return@onMain
        val recognizer = client
        if (recognizer == null) {
            result(null, "Mô hình tiếng Việt chưa sẵn sàng.")
            return@onMain
        }
        if (strokes.all { it.isEmpty() }) {
            result(null, "Hãy viết ít nhất một nét.")
            return@onMain
        }
        if (pendingRecognition != null) {
            result(null, "Đang nhận dạng dòng trước.")
            return@onMain
        }
        pendingRecognition = result
        val id = ++recognitionId
        main.postDelayed(recognitionTimeout, 30_000L)
        try {
            val ink = Ink.builder()
            for (points in strokes) {
                if (points.isEmpty()) continue
                val stroke = Ink.Stroke.builder()
                for (point in points) {
                    require(point.x.isFinite() && point.y.isFinite())
                    stroke.addPoint(Ink.Point.create(point.x, point.y, point.time))
                }
                ink.addStroke(stroke.build())
            }
            recognizer.recognize(ink.build()).addOnCompleteListener { task ->
                if (closed || id != recognitionId || pendingRecognition == null) return@addOnCompleteListener
                if (!task.isSuccessful) {
                    finishRecognition(null, "Nhận dạng thất bại. Thử kiểm tra lại mô hình tiếng Việt.")
                    return@addOnCompleteListener
                }
                val text = recognitionChoices(task.result.candidates.map { it.text })
                if (text.isEmpty()) finishRecognition(null, "Chưa đọc được nét này. Hãy viết lại.")
                else finishRecognition(text, null)
            }
        } catch (_: Exception) {
            finishRecognition(null, "Không xử lý được dữ liệu nét viết.")
        }
    }

    fun close() = onMain {
        closed = true
        main.removeCallbacks(recognitionTimeout)
        main.removeCallbacks(timeout)
        pendingPrepare = null
        pendingRecognition = null
        client?.close()
        client = null
    }
}
