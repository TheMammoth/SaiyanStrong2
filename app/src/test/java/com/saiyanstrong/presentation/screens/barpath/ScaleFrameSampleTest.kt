package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScaleFrameSampleTest {
    private fun sample(ms: Long, shiftPx: Double, lost: Boolean = false) = BarPathSample(
        timestampMs = ms, xPx = 100.0, yPx = 100.0, interpolated = lost,
        homography = doubleArrayOf(1.0, 0.0, shiftPx, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
    )

    @Test
    fun `picks the frame with the camera where it was at the tap`() {
        val samples = listOf(sample(0, 5.0), sample(33, 0.0, lost = true), sample(66, 1.0), sample(99, 3.0))
        assertEquals(66L, scaleFrameSample(samples, emptyList(), 1080, 1920)!!.timestampMs)
        assertNull(scaleFrameSample(emptyList(), emptyList(), 1080, 1920))
    }
}
