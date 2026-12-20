package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BarPathSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1 px = 1 mm; frames every 33 ms, so 3 m/s ≈ 99 px per frame. */
class TrackGateTest {
    private fun sample(i: Int, y: Double, confidence: Double = 0.9) =
        BarPathSample(i * 33L, 500.0, y, stableXPx = 500.0, stableYPx = y, confidence = confidence)

    @Test
    fun `normal motion is untouched`() {
        val samples = (0 until 60).map { sample(it, 1000.0 - it * 15.0, if (it == 30) 1.0 else 0.9) }  // 0.45 m/s
        assertTrue(TrackGate.rejectJumps(samples, 0.001).none { it.interpolated })
    }

    @Test
    fun `a glitch before the tap frame is rejected and interpolated over`() {
        // Tap at frame 90 (confidence 1.0); frames 12..27 jump off-screen, then the track comes back.
        val samples = (0 until 120).map { i ->
            when {
                i in 12..27 -> sample(i, -2500.0)
                i == 90 -> sample(i, 1000.0, confidence = 1.0)
                else -> sample(i, 1000.0)
            }
        }
        val out = TrackGate.rejectJumps(samples, 0.001)
        (12..27).forEach { i ->
            assertTrue("frame $i", out[i].interpolated)
            assertEquals(1000.0, out[i].stableYPx!!, 1e-9)
            assertEquals(1000.0, out[i].yPx, 1e-9)
        }
        assertFalse(out[11].interpolated)
        assertFalse(out[28].interpolated)
    }

    @Test
    fun `a single-frame spike just over 3 m per s is rejected, just under is kept`() {
        val samples = (0 until 10).map { sample(it, 1000.0, if (it == 0) 1.0 else 0.9) }.toMutableList()
        samples[5] = sample(5, 1000.0 - 105.0)  // 105 mm in 33 ms = 3.2 m/s
        assertTrue(TrackGate.rejectJumps(samples, 0.001)[5].interpolated)
        samples[5] = sample(5, 1000.0 - 90.0)  // 2.7 m/s
        assertFalse(TrackGate.rejectJumps(samples, 0.001)[5].interpolated)
    }

    @Test
    fun `points the tracker already lost stay lost`() {
        val samples = (0 until 10).map { sample(it, 1000.0, if (it == 0) 1.0 else 0.9) }
            .mapIndexed { i, s -> if (i == 4) s.copy(interpolated = true) else s }
        assertTrue(TrackGate.rejectJumps(samples, 0.001)[4].interpolated)
    }
}
