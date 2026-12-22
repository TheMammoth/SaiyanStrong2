package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoTrimDetectorTest {

    /** One sample every 100 ms over [durationS] s; energy = [burst] inside the burst windows, else noise. */
    private fun samples(durationS: Int, bursts: List<LongRange>, burst: Double = 20.0, noise: Double = 1.0) =
        (0 until durationS * 10).map { i ->
            val t = i * 100_000L
            MotionSample(t, if (bursts.any { t in it }) burst else noise + (i % 3) * 0.2)
        }

    @Test
    fun rangePadsOneSecondAroundTheMovement() {
        val range = AutoTrimDetector.suggest(samples(17, listOf(8_400_000L..13_300_000L)), 17_000_000L)!!
        // Smoothing (3 samples) widens the burst by one sample on each side.
        assertEquals(8_400_000L - 100_000L - AutoTrimDetector.PAD_US, range.startUs)
        assertEquals(13_300_000L + 100_000L + AutoTrimDetector.PAD_US, range.endUs)
    }

    @Test
    fun rangeCoversFirstToLastBurst() {
        val range = AutoTrimDetector.suggest(
            samples(20, listOf(5_000_000L..6_000_000L, 12_000_000L..13_000_000L)), 20_000_000L
        )!!
        assertEquals(true, range.startUs <= 4_000_000L)
        assertEquals(true, range.endUs >= 14_000_000L)
    }

    @Test
    fun rangeIsClampedToTheVideo() {
        val range = AutoTrimDetector.suggest(samples(5, listOf(0L..4_900_000L)), 5_000_000L)
        // Movement everywhere: the peak isn't well above the median floor → no suggestion.
        assertNull(range)
        val edge = AutoTrimDetector.suggest(samples(10, listOf(0L..1_000_000L)), 10_000_000L)!!
        assertEquals(0L, edge.startUs)
    }

    @Test
    fun stillVideoGivesNoSuggestion() {
        assertNull(AutoTrimDetector.suggest(samples(10, emptyList()), 10_000_000L))
    }

    @Test
    fun tooFewSamplesGivesNoSuggestion() {
        assertNull(AutoTrimDetector.suggest(listOf(MotionSample(0, 1.0), MotionSample(1, 9.0)), 1_000_000L))
    }
}
