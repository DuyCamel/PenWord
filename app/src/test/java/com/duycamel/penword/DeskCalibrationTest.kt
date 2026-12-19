package com.duycamel.penword

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeskCalibrationTest {
    private val corners = listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)

    @Test fun mapsFourCornersAndIndependentInteriorPointOnInclinedDesk() {
        fun project(x: Float, y: Float) =
            (.1f + .8f * x) / (1f + .5f * y) to (.1f + .8f * y) / (1f + .5f * y)
        val desk = requireNotNull(DeskCalibration.from(corners.map { project(it.first, it.second) }, 200f, 100f))
        assertEquals(2f, desk.aspectRatio)
        for ((x, y) in corners + listOf(.5f to .5f, .25f to .75f)) {
            val (px, py) = project(x, y)
            val (u, v) = requireNotNull(desk.map(px, py))
            assertEquals(x, u, 1e-5f)
            assertEquals(y, v, 1e-5f)
        }
        assertNull(desk.map(.01f, .4f))
        assertNull(desk.map(.5f, .95f))
        assertNull(desk.map(Float.NaN, .5f))
    }

    @Test fun rejectsBadOrientationRepeatedCornersAndWrongDimensions() {
        assertNull(DeskCalibration.from(corners.reversed(), 150f, 100f))
        assertNull(DeskCalibration.from(corners.take(3) + corners.first(), 150f, 100f))
        assertNull(DeskCalibration.from(corners.take(3), 150f, 100f))
        assertNull(DeskCalibration.from(corners, 150f, 0f))
        assertNull(DeskCalibration.from(corners, Float.NaN, 100f))
        val desk = requireNotNull(DeskCalibration.from(corners, 120f, 80f))
        assertEquals(.25f to .25f, desk.map(.25f, .25f))
    }
}
