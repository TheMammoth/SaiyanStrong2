package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultVideoSupportTest {
    @Test
    fun `label has lift, set n of N, type, weight and reps`() {
        assertEquals("Deadlift · Set 2/4 · Work · 250 kg × 1", resultLabel("Deadlift", 2, 4, SetType.WORK, 250.0, 1))
        assertEquals("Squat · Set 1/1 · Warm-up", resultLabel("Squat", 1, 1, SetType.WARMUP, 0.0, 3))
    }

    private fun rep(liftOff: Long, concEnd: Long, eccStart: Long?, eccDur: Long?) = RepMetrics(
        liftOffMs = liftOff, concentricEndMs = concEnd, romCm = 50.0, fullLockoutCm = 52.0,
        meanConcentricVelocityMs = 0.3, peakVelocity = VelocityAtHeight(0.4, 20.0, liftOff + 100),
        stickingPoint = null, secondPeak = null, driftMinCm = 0.0, driftMaxCm = 0.0,
        eccentricDurationMs = eccDur, peakEccentricVelocityMs = null, series = emptyList(), eccentricStartMs = eccStart,
    )

    @Test
    fun `rep range is the lift with its lowering, whichever comes first`() {
        assertEquals(1000L..4500L, repPlayRange(rep(1000, 3000, 3200, 1300)))
        // Squat: start at the lowering, stop at the end of the lift.
        assertEquals(500L..3500L, repPlayRange(rep(2000, 3500, 500, 1200)))
        assertEquals(2000L..3500L, repPlayRange(rep(2000, 3500, null, null)))
    }

    @Test
    fun `lowering time has one decimal`() {
        assertEquals("%.1f s".format(1.2), loweringTime(rep(2000, 3500, 500, 1180)))
        assertEquals(null, loweringTime(rep(2000, 3500, null, null)))
    }

    @Test
    fun `speed cycles and frame interval is the median gap`() {
        assertEquals(0.5f, nextPlaybackSpeed(0.25f))
        assertEquals(1f, nextPlaybackSpeed(0.5f))
        assertEquals(1.5f, nextPlaybackSpeed(1f))
        assertEquals(2f, nextPlaybackSpeed(1.5f))
        assertEquals(0.25f, nextPlaybackSpeed(2f))
        val samples = listOf(0L, 33L, 66L, 100L, 200L).map { BarPathSample(timestampMs = it, xPx = 0.0, yPx = 0.0) }
        assertEquals(34L, frameIntervalMs(samples))
        assertEquals(33L, frameIntervalMs(emptyList()))
    }

    @Test
    fun `label and numbers stay inside the picture and clear of the close button`() {
        val narrow = pictureOverlayPlace(FittedRect(80f, 0f, 240f, 600f))
        assertEquals(OverlayPlace(88f, 8f, 224f, 0f, 0f), narrow)
        val full = pictureOverlayPlace(FittedRect(0f, 0f, 400f, 700f))
        assertEquals(OverlayPlace(8f, 8f, 384f, 48f, 40f), full)
        val letterboxed = pictureOverlayPlace(FittedRect(0f, 200f, 400f, 225f))
        assertEquals(OverlayPlace(8f, 208f, 384f, 0f, 0f), letterboxed)
    }
}
