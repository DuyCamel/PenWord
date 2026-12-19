package com.duycamel.penword

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BlueMarkerTest {
    private val detector = BlueMarker()

    // 48 x 32 luma pixels. Neither chroma buffer starts at index zero.
    private class Frame(interleaved: Boolean = false) {
        private val stride = if (interleaved) 2 else 1
        private val bytes = ByteBuffer.allocateDirect(16 * 55 + 10)
        val u = ChromaPlane(bytes.duplicate().apply { position(5) }, 55, stride)
        val v = ChromaPlane(
            (if (interleaved) bytes.duplicate() else ByteBuffer.allocate(16 * 31 + 10))
                .apply { position(6) },
            if (interleaved) 55 else 31, stride
        )

        fun blue(left: Int, top: Int, width: Int, height: Int) = apply {
            for (x in left until left + width) for (y in top until top + height) {
                u.buffer.put(5 + y * u.rowStride + x * stride, 201.toByte())
                v.buffer.put(6 + y * v.rowStride + x * stride, 103)
            }
        }
    }

    private fun locate(frame: Frame, rotation: Int = 0) =
        detector.locate(frame.u, frame.v, 0, 0, 48, 32, rotation)

    private fun checkPoint(expectedX: Float, expectedY: Float, point: Pair<Float, Float>?) {
        assertEquals(expectedX, requireNotNull(point).first, 1e-6f)
        assertEquals(expectedY, point.second, 1e-6f)
    }

    @Test fun rotatesUprightAndHonoursOffsetsPaddingAndPixelStride() {
        for (interleaved in listOf(false, true)) {
            val frame = Frame(interleaved).blue(4, 9, 4, 2)
            checkPoint(.25f, .625f, locate(frame))
            checkPoint(.375f, .25f, locate(frame, 90))
            checkPoint(.75f, .375f, locate(frame, 180))
            checkPoint(.625f, .75f, locate(frame, 270))
            assertNull(locate(frame, 45))
            assertEquals(5, frame.u.buffer.position())
            assertEquals(6, frame.v.buffer.position())
        }
    }

    @Test fun cropUsesOnlyVisiblePixelsEvenWhenChromaCellsAreClipped() {
        val frame = Frame().blue(0, 0, 5, 4).blue(17, 10, 3, 3)
        // Intersection with the second component is [34,39) x [20,25).
        checkPoint(25.5f / 28, 13.5f / 16, detector.locate(frame.u, frame.v, 11, 9, 28, 16, 0))
    }

    @Test fun picksLargestValidComponentAndRejectsLargeBackground() {
        val frame = Frame().blue(0, 0, 6, 5).blue(9, 8, 3, 2).blue(19, 12, 4, 3)
        checkPoint(42f / 48, 27f / 32, locate(frame))
    }

    @Test fun oneFrameDotThenLossThenNewDot() {
        checkPoint(2f / 48, 2f / 32, locate(Frame().blue(0, 0, 2, 2)))
        assertNull(locate(Frame()))
        assertNull(locate(Frame().blue(2, 5, 1, 1)))
        checkPoint(46f / 48, 30f / 32, locate(Frame().blue(22, 14, 2, 2)))
    }

    @Test fun rejectsInvalidCropAndTruncatedBuffer() {
        val frame = Frame().blue(0, 0, 3, 3)
        assertNull(detector.locate(frame.u, frame.v, -1, 0, 48, 32, 0))
        assertNull(detector.locate(frame.u, frame.v, 0, 0, 0, 0, 0))
        frame.v.buffer.limit(450)
        assertNull(locate(frame))
    }
}
