package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.BarPathSample
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackShiftTest {

    @Test
    fun `raw and camera-corrected position both move to the plate's centre`() {
        // The camera went 10 px to the side and closer: 2 px here are 1 px on the reference frame.
        val closer = doubleArrayOf(0.5, 0.0, 10.0, 0.0, 0.5, 0.0, 0.0, 0.0, 1.0)
        val samples = listOf(
            BarPathSample(0L, 100.0, 200.0, stableXPx = 60.0, stableYPx = 100.0, homography = closer),
            BarPathSample(33L, 100.0, 200.0, stableXPx = 100.0, stableYPx = 200.0),
        )
        val (withCamera, without) = shiftTrack(samples, 8.0, -6.0)
        assertEquals(108.0, withCamera.xPx, 1e-9)
        assertEquals(194.0, withCamera.yPx, 1e-9)
        assertEquals(64.0, withCamera.stableXPx!!, 1e-9)
        assertEquals(97.0, withCamera.stableYPx!!, 1e-9)
        assertEquals(108.0, without.stableXPx!!, 1e-9)
        assertEquals(194.0, without.stableYPx!!, 1e-9)
    }
}
