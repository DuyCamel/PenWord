package com.duycamel.penword

/** Map the four corners of an upright image region to a flat writing surface. */
internal class DeskCalibration private constructor(
    val aspectRatio: Float,
    private val transform: DoubleArray
) {
    fun map(x: Float, y: Float): Pair<Float, Float>? {
        val h = transform
        val z = h[6] * x + h[7] * y + h[8]
        if (kotlin.math.abs(z) < 1e-10) return null
        val u = (h[0] * x + h[1] * y + h[2]) / z
        val v = (h[3] * x + h[4] * y + h[5]) / z
        // Allow round-off at a calibrated edge but never draw outside the desk.
        if (u !in -1e-6..1.000001 || v !in -1e-6..1.000001) return null
        return u.coerceIn(0.0, 1.0).toFloat() to v.coerceIn(0.0, 1.0).toFloat()
    }

    companion object {
        /** Clockwise screen coordinates, starting at the top left. */
        fun from(corners: List<Pair<Float, Float>>, widthMm: Float, heightMm: Float): DeskCalibration? {
            val ratio = widthMm / heightMm
            if (corners.size != 4 || widthMm <= 0f || heightMm <= 0f ||
                !ratio.isFinite() || ratio <= 0f) return null
            val x = corners.map { it.first.toDouble() }
            val y = corners.map { it.second.toDouble() }
            for (i in 0..3) {
                if (x[i] !in 0.0..1.0 || y[i] !in 0.0..1.0) return null
                val j = (i + 1) % 4
                val k = (i + 2) % 4
                val cross = (x[j] - x[i]) * (y[k] - y[j]) - (y[j] - y[i]) * (x[k] - x[j])
                if (cross < 1e-5) return null
            }
            if (x[0] + x[3] >= x[1] + x[2] || y[0] + y[1] >= y[2] + y[3]) return null

            // Build unit square -> quadrilateral and use its adjugate for the
            // inverse. Homogeneous division cancels the determinant.
            val dx = x[0] - x[1] + x[2] - x[3]
            val dy = y[0] - y[1] + y[2] - y[3]
            val det = (x[1] - x[2]) * (y[3] - y[2]) - (x[3] - x[2]) * (y[1] - y[2])
            val g = (dx * (y[3] - y[2]) - dy * (x[3] - x[2])) / det
            val h = (dy * (x[1] - x[2]) - dx * (y[1] - y[2])) / det
            val a = (1 + g) * x[1] - x[0]
            val b = (1 + h) * x[3] - x[0]
            val c = x[0]
            val d = (1 + g) * y[1] - y[0]
            val e = (1 + h) * y[3] - y[0]
            val f = y[0]
            return DeskCalibration(ratio, doubleArrayOf(
                e - f * h, c * h - b, b * f - c * e,
                f * g - d, a - c * g, c * d - a * f,
                d * h - e * g, b * g - a * h, a * e - b * d
            ))
        }
    }
}
