package com.duycamel.penword

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

internal class Pad(context: Context, private val changed: () -> Unit) : View(context) {
    constructor(context: Context) : this(context, {})
    val lines = mutableListOf<MutableList<InkPoint>>()
    // Store strokes in a single coordinate space even if the keyboard or
    // status message changes the available view size during a line.
    private var inkWidth = 0f
    private var inkHeight = 0f
    private val clock = InkClock()
    var active = false
        private set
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

    fun snapshot(): Drawing? = if (lines.isEmpty()) null else
        Drawing(inkWidth, inkHeight, cameraMode, lines.map { it.toList() })

    fun restore(drawing: Drawing?) {
        active = false
        clock.reset()
        lines.clear()
        if (drawing != null) {
            inkWidth = drawing.width
            inkHeight = drawing.height
            cameraMode = drawing.camera
            drawing.strokes.mapTo(lines) { it.toMutableList() }
        }
        invalidate()
    }

    private var lastSnapshot = 0L
    fun end() {
        if (!active) return
        active = false
        changed()
    }
    fun undo() {
        end()
        if (lines.isNotEmpty()) {
            lines.removeAt(lines.lastIndex)
            changed()
            invalidate()
        }
    }
    private fun point(x: Float, y: Float, t: Long) {
        if (!active) lines.add(mutableListOf())
        active = true
        val previous = lines.last().lastOrNull() ?: lines.getOrNull(lines.size - 2)?.lastOrNull()
        val time = clock.relative(t, previous?.time)
        lines.last().add(InkPoint(x, y, time))
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastSnapshot >= 750) {
            lastSnapshot = now
            changed()
        }
        invalidate()
    }
    fun fromCamera(x: Float, y: Float, t: Long, aspectRatio: Float) {
        if (locked || !cameraMode) return
        if (!(400f * aspectRatio).isFinite() || aspectRatio <= 0f) return end()
        if (lines.isEmpty()) {
            inkHeight = 400f
            inkWidth = inkHeight * aspectRatio
        }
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
