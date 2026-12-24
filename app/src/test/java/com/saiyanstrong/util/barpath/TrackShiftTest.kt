package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.BarPathSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TrackShiftTest {

    @Test
    fun `raw and camera-corrected position both move to the plate's centre`() {
        // The camera went 10 px to the side and closer: 2 px here are 1 px on the reference frame.
        val closer = doubleArrayOf(0.5, 0.0, 10.0, 0.0, 0.5, 0.0, 0.0, 0.0, 1.0)
        val samples = listOf(
            BarPathSample(0L, 100.0, 200.0, stableXPx = 60.0, stableYPx = 100.0, homography = closer),
            BarPathSample(33L, 100.0, 200.0, stableXPx = 100.0, stableYPx = 200.0, otherXPx = 101.0, otherYPx = 202.0),
        )
        val (withCamera, without) = shiftTrack(samples, PlateLine(1.0, 8.0, -6.0))
        assertEquals(108.0, withCamera.xPx, 1e-9)
        assertEquals(194.0, withCamera.yPx, 1e-9)
        assertEquals(64.0, withCamera.stableXPx!!, 1e-9)
        assertEquals(97.0, withCamera.stableYPx!!, 1e-9)
        assertEquals(108.0, without.stableXPx!!, 1e-9)
        assertEquals(194.0, without.stableYPx!!, 1e-9)
        assertEquals(109.0, without.otherXPx!!, 1e-9)
        assertEquals(196.0, without.otherYPx!!, 1e-9)
    }

    @Test
    fun `the biggest plate behind moves less than the one in front`() {
        val samples = listOf(BarPathSample(0L, 300.0, 1000.0), BarPathSample(33L, 300.0, 600.0))
        val moved = shiftTrack(samples, PlateLine(0.95, 20.0, 30.0))
        assertEquals(0.95 * 400, moved[0].yPx - moved[1].yPx, 1e-9)
        assertEquals(305.0, moved[0].xPx, 1e-9)
    }

    /** Followed plate at 12 heights, the biggest at 0.95 × that + (15, 40). */
    private fun pairs(travelPx: Double) = List(12) { i ->
        val y = 600.0 + travelPx * i / 11
        PlatePair(300.0 + i % 3 to y, 0.95 * (300.0 + i % 3) + 15 to 0.95 * y + 40)
    }

    @Test
    fun `one line, also with a frame that is wrong`() {
        val wrong = pairs(260.0).toMutableList()
        wrong[4] = wrong[4].copy(biggest = wrong[4].biggest.first + 5 to wrong[4].biggest.second - 30)
        for (list in listOf(pairs(260.0), wrong)) {
            val line = fitPlateLine(list, minSpread = 25.0)
            assertNotNull(line)
            assertEquals(0.95, line!!.slope, 0.002)
            assertEquals(15.0, line.x, 1.0)
            assertEquals(40.0, line.y, 1.5)
        }
    }

    @Test
    fun `no line when the bar hardly moves, with few frames, or with a slope that can't be`() {
        assertNull(fitPlateLine(pairs(20.0), minSpread = 25.0))
        assertNull(fitPlateLine(pairs(260.0).take(5), minSpread = 25.0))
        assertNull(fitPlateLine(pairs(260.0).map { it.copy(biggest = it.followed.first to 0.5 * it.followed.second) }, minSpread = 25.0))
    }

    @Test
    fun `moving first and going through a point`() {
        val line = PlateLine(0.9, 10.0, 20.0)
        assertEquals(line.at(103.0, 196.0), line.afterMove(3.0, -4.0).at(100.0, 200.0))
        val (x, y) = line.through(100.0 to 200.0, 150.0 to 260.0).at(100.0, 200.0)
        assertEquals(150.0, x, 1e-9)
        assertEquals(260.0, y, 1e-9)
    }
}
