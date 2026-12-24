package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PostVideoSupportTest {
    private fun rep(liftOff: Long, end: Long) = RepMetrics(
        liftOffMs = liftOff, concentricEndMs = end, romCm = 50.0, fullLockoutCm = 52.0,
        meanConcentricVelocityMs = 0.3, peakVelocity = VelocityAtHeight(0.4, 20.0, liftOff + 100),
        stickingPoint = null, secondPeak = null, driftMinCm = 0.0, driftMaxCm = 0.0,
        eccentricDurationMs = null, peakEccentricVelocityMs = null, series = emptyList(), eccentricStartMs = null,
    )

    @Test
    fun `new video - exported time starts at the trim start`() {
        val cut = clipCut(4_000L..9_000L, timeOffsetMs = 0L)
        assertEquals(4_000L, cut.fileStartMs)
        assertEquals(9_000L, cut.fileEndMs)
        assertEquals(4_000L, cut.originalMs(0L))
        assertEquals(5_500L, cut.originalMs(1_500_000L))
    }

    @Test
    fun `saved clip - its zero is later in the original video`() {
        // Trimmed from 4.0 s; the clip starts at the key frame before it, 3.2 s.
        val cut = clipCut(4_000L..9_000L, timeOffsetMs = 3_200L)
        assertEquals(800L, cut.fileStartMs)
        assertEquals(5_800L, cut.fileEndMs)
        assertEquals(4_000L, cut.originalMs(0L))
        assertEquals(5_500L, cut.originalMs(1_500_000L))
    }

    @Test
    fun `a clip that starts after the asked time keeps the right time`() {
        val cut = clipCut(4_000L..Long.MAX_VALUE, timeOffsetMs = 4_100L)
        assertEquals(0L, cut.fileStartMs)
        assertNull(cut.fileEndMs)
        assertEquals(4_100L, cut.originalMs(0L))
    }

    @Test
    fun `one rep has half a second around it, inside the trim`() {
        assertEquals(1_500L..3_500L, postRange(rep(2_000, 3_000), 0L, 10_000L))
        assertEquals(1_800L..3_200L, postRange(rep(2_000, 3_000), 1_800L, 3_200L))
        assertEquals(1_500L..3_500L, postRange(rep(2_000, 3_000), 0L, 0L))
    }

    @Test
    fun `the whole clip is the trimmed part`() {
        assertEquals(1_000L..8_000L, postRange(null, 1_000L, 8_000L))
        assertEquals(1_000L..Long.MAX_VALUE, postRange(null, 1_000L, 0L))
    }

    @Test
    fun `this rep is the one playing or the nearest`() {
        val reps = listOf(rep(1_000, 2_000), rep(5_000, 6_000))
        assertEquals(0, nearestRep(reps, 1_500L))
        assertEquals(0, nearestRep(reps, 3_000L))
        assertEquals(1, nearestRep(reps, 4_500L))
        assertNull(nearestRep(emptyList(), 0L))
    }

    @Test
    fun `short side is at most 1080 and never enlarged`() {
        assertEquals(1080 to 1920, postVideoSize(2160, 3840))
        assertEquals(1920 to 1080, postVideoSize(3840, 2160))
        assertEquals(720 to 1280, postVideoSize(720, 1280))
        assertEquals(1080 to 2400, postVideoSize(1080, 2400))
    }
}
