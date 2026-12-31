package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The speed to read peaks from, on a known lift: still for 1.5 s, up 50 cm in 1 s, still again. 1 px = 1 mm. */
class SpeedCurveTest {
    private val truePeak = 0.25 * PI

    private fun signal(fps: Double, lost: (Double) -> Boolean = { false }): BarSignal =
        BarSignalBuilder.build((0..(4 * fps).toInt()).map { it / fps }.map { t ->
            val height = 0.25 * (1 - cos(PI * (t - 1.5).coerceIn(0.0, 1.0)))
            BarPathSample((t * 1000).toLong(), 300.0, 900 - height * 1000, interpolated = lost(t))
        }, 0.001)!!

    private fun rep(signal: BarSignal) = RepMetricsCalculator.compute(signal, VideoRepDetector.detect(signal)).single()

    @Test
    fun `the peak of a known lift at 30, 60 and 120 fps`() {
        for (fps in listOf(30.0, 60.0, 120.0)) assertEquals("$fps fps", truePeak, rep(signal(fps)).peakVelocity.velocityMs, 0.02)
    }

    @Test
    fun `too few frames per second - the normal smoothing`() {
        val signal = signal(10.0)
        assertArrayEquals(signal.velocityMs, signal.curveVelocityMs, 0.0)
    }

    @Test
    fun `a gap never makes a peak`() {
        val signal = signal(60.0) { it > 1.85 && it < 2.15 }
        signal.tMs.forEachIndexed { i, t -> if (t > 1860 && t < 2140) assertFalse("at $t", signal.isMeasured[i]) }
        val peak = rep(signal).peakVelocity
        assertFalse("peak at ${peak.tMs}", peak.tMs in 1870L..2130L)
        // The fastest moment is in the gap: at its edges the bar does 0.70 m/s.
        assertEquals(truePeak * sin(PI * 0.35), peak.velocityMs, 0.06)
    }

    @Test
    fun `a short gap is filtered over`() {
        val signal = signal(60.0) { it > 1.95 && it < 2.05 }
        assertTrue(signal.isMeasured.all { it })
        assertEquals(truePeak, rep(signal).peakVelocity.velocityMs, 0.03)
    }

    @Test
    fun `a very short part between two gaps keeps the normal smoothing`() {
        val signal = signal(60.0) { (it > 1.6 && it < 1.95) || (it > 2.05 && it < 2.4) }
        val middle = signal.tMs.indexOfFirst { it >= 2000.0 }
        assertTrue(signal.isMeasured[middle])
        assertEquals(signal.velocityMs[middle], signal.curveVelocityMs[middle], 0.0)
    }

    @Test
    fun `no slow place and no second peak in a gap`() {
        // Fast, slow, fast: the slow place at 3 can't be seen.
        val speeds = doubleArrayOf(0.0, 0.5, 0.3, 0.1, 0.3, 0.5, 0.0)
        assertEquals(3, RepMetricsCalculator.stickingPoint(speeds, 0, 6))
        val isMeasured = BooleanArray(7) { it != 3 }
        assertEquals(null, RepMetricsCalculator.stickingPoint(speeds, 0, 6, isMeasured))
    }
}
