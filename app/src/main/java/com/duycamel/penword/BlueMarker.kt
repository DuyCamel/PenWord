package com.duycamel.penword

import java.nio.ByteBuffer

internal class ChromaPlane(val buffer: ByteBuffer, val rowStride: Int, val pixelStride: Int) {
    fun covers(lastCol: Int, lastRow: Int): Boolean {
        if (pixelStride <= 0 || rowStride <= 0) return false
        val colOffset = lastCol.toLong() * pixelStride
        return colOffset < rowStride && lastRow.toLong() * rowStride + colOffset < buffer.remaining()
    }
}

/** Single-worker detector. Reuse the binary mask and queue across frames. */
internal class BlueMarker {
    private var mask = BooleanArray(0)
    private var queue = IntArray(0)

    fun locate(
        u: ChromaPlane, v: ChromaPlane,
        left: Int, top: Int, width: Int, height: Int, rotation: Int
    ): Pair<Float, Float>? {
        if (width < 2 || height < 2 || left < 0 || top < 0) return null
        if (left > Int.MAX_VALUE - width || top > Int.MAX_VALUE - height) return null
        // U and V have one sample per 2x2 luma pixels. Respect device-specific
        // row padding and both planar and interleaved chroma layouts.
        val x0 = left / 2
        val y0 = top / 2
        val lastCol = (left + width - 1) / 2
        val lastRow = (top + height - 1) / 2
        if (!u.covers(lastCol, lastRow) || !v.covers(lastCol, lastRow)) return null
        val cols = lastCol - x0 + 1
        val rows = lastRow - y0 + 1
        val size = cols * rows
        if (mask.size < size) {
            mask = BooleanArray(size)
            queue = IntArray(size)
        }
        val ub = u.buffer
        val vb = v.buffer
        val us = u.pixelStride
        val vs = v.pixelStride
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
        var best = 0L
        var cx = 0f
        var cy = 0f
        val maxArea = width.toLong() * height / 16
        for (start in 0 until size) {
            if (!mask[start]) continue
            var head = 0
            var tail = enqueue(start, 0)
            var sx = 0L
            var sy = 0L
            var area = 0L
            while (head < tail) {
                val i = queue[head++]
                val x = i % cols
                val y = i / cols
                // Odd crop boundaries can leave just part of a 2×2 cell.
                // Sum twice each visible rectangle's centre, weighted by its area.
                val px = (x0 + x) * 2 - left
                val py = (y0 + y) * 2 - top
                val l = maxOf(0, px)
                val t = maxOf(0, py)
                val r = minOf(width, px + 2)
                val b = minOf(height, py + 2)
                val pixels = (r - l) * (b - t)
                area += pixels
                sx += (l.toLong() + r) * pixels
                sy += (t.toLong() + b) * pixels
                if (x > 0) tail = enqueue(i - 1, tail)
                if (x + 1 < cols) tail = enqueue(i + 1, tail)
                if (y > 0) tail = enqueue(i - cols, tail)
                if (y + 1 < rows) tail = enqueue(i + cols, tail)
            }
            // Keep a 4×4 marker even for a single frame. Ignore isolated specks.
            if (area in 16L..maxArea && area > best) {
                best = area
                cx = sx / (2f * area * width)
                cy = sy / (2f * area * height)
            }
        }
        if (best == 0L) return null
        return when (rotation) {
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
