package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.TrackedFrame
import com.saiyanstrong.domain.model.VelocityAtHeight
import com.saiyanstrong.domain.util.ConfidenceLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumbersStripTest {

    private fun rep(sticking: VelocityAtHeight? = null) = RepMetrics(
        liftOffMs = 1000, concentricEndMs = 2000, romCm = 50.0, fullLockoutCm = 50.0, meanConcentricVelocityMs = 0.5,
        peakVelocity = VelocityAtHeight(0.8, 20.0, 1100), stickingPoint = sticking, secondPeak = null, driftMinCm = 0.0, driftMaxCm = 0.0,
        eccentricDurationMs = null, peakEccentricVelocityMs = null, series = emptyList()
    )

    /** A lift from 80% of the height up to [topShare], filmed at 1920 × 1080. */
    private fun lift(topShare: Double) = (0..10).map { i ->
        BarPathSample(timestampMs = 1000L + i * 100, xPx = 900.0, yPx = 1080 * (0.8 - (0.8 - topShare) * i / 10))
    }

    @Test
    fun `only a picture wider than high has the strip`() {
        assertTrue(hasNumbersStrip(1920, 1080))
        assertFalse(hasNumbersStrip(1080, 1080))
        assertFalse(hasNumbersStrip(1080, 1920))
    }

    @Test
    fun `label and strip never take more than a quarter of the height`() {
        listOf(1920 to 1080, 1440 to 1080, 2400 to 1000, 3840 to 1080, 1100 to 1080).forEach { (width, height) ->
            assertTrue("$width x $height", stripEndShare(width, height) <= 0.25f + 1e-5f)
        }
        assertEquals(1f, stripScale(1920, 1080), 0f)
        assertTrue(stripScale(2400, 1000) < 1f)
    }

    @Test
    fun `strip goes to the bottom when the path gets behind it at the top`() {
        assertFalse(stripAtBottom(lift(0.5), listOf(rep()), 1920, 1080))
        assertTrue(stripAtBottom(lift(0.2), listOf(rep()), 1920, 1080))
        // Without a path it stays at the top, and a high picture has no strip.
        assertFalse(stripAtBottom(emptyList(), listOf(rep()), 1920, 1080))
        assertFalse(stripAtBottom(lift(0.2), listOf(rep()), 1080, 1920))
    }

    @Test
    fun `only what is drawn counts for the place of the strip`() {
        val setup = BarPathSample(timestampMs = 100, xPx = 900.0, yPx = 20.0)
        val lost = BarPathSample(timestampMs = 1550, xPx = 900.0, yPx = 20.0, interpolated = true)
        assertFalse(stripAtBottom(listOf(setup, lost) + lift(0.5), listOf(rep()), 1920, 1080))
    }

    @Test
    fun `a phone that moves later can bring the path behind the strip`() {
        fun moved(up: Double) = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, up, 0.0, 0.0, 1.0)
        val still = lift(0.5).map { it.copy(stableXPx = it.xPx, stableYPx = it.yPx, homography = moved(0.0)) }
        assertEquals(540.0, pathTopPx(still, listOf(rep()))!!, 1e-6)
        // After the lift everything in the picture is 400 px higher.
        val after = BarPathSample(timestampMs = 3000, xPx = 900.0, yPx = 140.0, stableXPx = 900.0, stableYPx = 540.0, homography = moved(400.0))
        assertEquals(140.0, pathTopPx(still + after, listOf(rep()))!!, 1e-6)
        assertTrue(stripAtBottom(still + after, listOf(rep()), 1920, 1080))
    }

    @Test
    fun `Peak is left out first, then Down`() {
        val names = listOf("Speed", "Height", "Average", "Peak", "Power", "ROM", "Down")
        fun shown(columnWidth: Float) = fitStrip(names.associateWith { columnWidth }, estWidth = 0f, available = 390f)
        assertEquals(names, shown(47f).names)
        assertEquals(1f, shown(47f).textScale, 0f)
        assertEquals(names, shown(52f).names) // a little smaller, still readable
        assertEquals(names - "Peak", shown(58f).names)
        assertEquals(names - "Peak" - "Down", shown(70f).names)
        // Nothing else is ever left out; then the text gets smaller.
        val tight = shown(100f)
        assertEquals(names - "Peak" - "Down", tight.names)
        assertTrue(tight.textScale < 0.9f)
    }

    @Test
    fun `the strip has the lines of the box with short names`() {
        val reps = listOf(rep())
        val before = stripLines(numberLines(readoutAt(0, reps), ConfidenceLevel.GREEN, mapOf(1000L to 662.0), hasLowering = true))
        assertEquals(listOf("Speed", "Height", "Average", "Peak", "Power", "ROM", "Down"), before.map { it.first })
        assertTrue(before.all { it.second == "—" })
        assertTrue(stripLines(numberLines(readoutAt(2500, reps), ConfidenceLevel.GREEN)).none { it.first == "Power" })
        assertEquals(listOf("Path only" to ""), stripLines(numberLines(readoutAt(2500, reps), ConfidenceLevel.RED)))
    }

    @Test
    fun `the sticking point is on the frame nearest to its time, not on the slowest one`() {
        // Slowest at lift-off and at the end of the lift.
        val speeds = listOf(0.05, 0.5, 0.3, 0.2, 0.45, 0.04)
        val frames = speeds.mapIndexed { i, speed -> TrackedFrame(1000L + i * 100, 0.0, 0.0, speed) }
        assertEquals(3, stickingFrameIndex(frames, rep(VelocityAtHeight(0.2, 25.0, 1310))))
        assertNull(stickingFrameIndex(frames, rep(sticking = null)))
        assertNull(stickingFrameIndex(frames, rep(VelocityAtHeight(0.2, 25.0, -1)))) // its time isn't known
        assertNull(stickingFrameIndex(frames, null))
        assertNull(stickingFrameIndex(emptyList(), rep(VelocityAtHeight(0.2, 25.0, 1310))))
    }

    @Test
    fun `rep card says which rep, and nothing about a sticking point that isn't there`() {
        val card = RepCardData(emptyList(), "Deadlift", 200.0, 0.5, 0.8, 0.5, 1.0, 0L, metrics = rep(), repNumber = 3)
        assertEquals("200 kg · Rep 3", repCardLine(card))
        assertEquals("200 kg", repCardLine(card.copy(repNumber = null)))
        assertEquals("Rep 3", repCardLine(card.copy(weightKg = 0.0)))
        assertTrue(repCardCells(card).none { it.first == "Sticking point" })
        assertTrue(repCardCells(card.copy(metrics = rep(VelocityAtHeight(0.2, 25.0, 1310)))).any { it.first == "Sticking point" })
    }
}
