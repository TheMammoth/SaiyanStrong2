package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.domain.usecase.AnalyzeBarPathUseCase
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class PathCorrectionTest {

    private val g = 9.81

    /** A straight-up 58 cm lift (1 px = 1 mm) filmed with the phone turned left by [deg]: gravity and picture agree. */
    private fun leaning(deg: Double): List<BarPathSample> {
        val a = Math.toRadians(deg)
        val lean = PhoneTilt.fromGravity(g * sin(a), g * cos(a), 0.0)
        return (0..58).map { i ->
            val up = i * 10.0
            BarPathSample(i * 33L, 300 + up * sin(a), 900 - up * cos(a), phoneLean = lean)
        }
    }

    @Test
    fun `a leaning phone gives a straight path and the full height, either way`() {
        listOf(-10.0, -4.0, 0.0, 4.0, 10.0).forEach { deg ->
            val signal = BarSignalBuilder.build(leaning(deg), 0.001)!!
            assertEquals("height at $deg", 0.58, signal.heightM.last() - signal.heightM.first(), 0.002)
            assertTrue("drift at $deg", signal.xM.all { kotlin.math.abs(it) < 0.001 })
        }
    }

    @Test
    fun `replay series uses the same correction`() {
        val analysis = AnalyzeBarPathUseCase().execute(leaning(10.0), 1000.0, 100.0, 0, 58 * 33L)
        assertEquals(58.0, analysis.rangeOfMotionCm, 0.1)
        assertEquals(0.0, analysis.barPathDeviationCm, 0.1)
    }

    @Test
    fun `measured lean replaces the outline's estimate, never adds to it`() {
        val tilt = PlateTilt(20.0, 0.9)
        val sample = BarPathSample(0, 0.0, 0.0, plateTilt = tilt)
        assertEquals(100 / 0.9, PathCorrection.of(listOf(sample)).down(0.0, 100.0), 1e-9)
        val measured = sample.copy(phoneLean = PhoneTilt(upDownDeg = -20.0, sidewaysDeg = 0.0))
        assertEquals(100 / cos(Math.toRadians(20.0)), PathCorrection.of(listOf(measured)).down(0.0, 100.0), 1e-9)
    }

    /** A 58 cm lift that drifts 10 cm sideways (1 px = 1 mm); sideways travel looks [shorter] times as long. */
    private fun drifting(shorter: Double, tilt: PlateTilt?): List<BarPathSample> = (0..58).map { i ->
        BarPathSample(i * 33L, 300 + 100 * shorter * i / 58.0, 900 - i * 10.0, plateTilt = tilt)
    }

    @Test
    fun `a turned camera gives the true drift, height and speed stay the same`() {
        val cos30 = cos(Math.toRadians(30.0))
        val turned = drifting(cos30, PlateTiltCalculator.compute(width = 300 * cos30, height = 300.0))
        val sideOn = BarSignalBuilder.build(drifting(1.0, null), 0.001)!!
        val corrected = BarSignalBuilder.build(turned, 0.001)!!
        assertEquals(0.10, corrected.xM.last() - corrected.xM.first(), 0.0005)
        assertArrayEquals(sideOn.heightM, corrected.heightM, 1e-9)
        assertArrayEquals(sideOn.velocityMs, corrected.velocityMs, 1e-9)
        assertArrayEquals(sideOn.lightVelocityMs, corrected.lightVelocityMs, 1e-9)

        val analysis = AnalyzeBarPathUseCase().execute(turned, 1000.0, 100.0, 0, 58 * 33L)
        assertEquals(10.0, analysis.barPathDeviationCm, 0.01)
        assertEquals(58.0, analysis.rangeOfMotionCm, 0.01)
    }

    @Test
    fun `the lean is undone first, then the turn`() {
        val a = Math.toRadians(5.0)
        val cos30 = cos(Math.toRadians(30.0))
        val lean = PhoneTilt.fromGravity(g * sin(a), g * cos(a), 0.0)
        val sample = BarPathSample(0, 0.0, 0.0, plateTilt = PlateTilt(30.0, 1.0), phoneLean = lean)
        val correction = PathCorrection.of(listOf(sample))
        // 100 px to the right and 580 px up, seen through the turn and then by the leaning phone.
        val seen = 100 * cos30
        val dx = seen * cos(a) + 580 * sin(a)
        val dy = seen * sin(a) - 580 * cos(a)
        assertEquals(100.0, correction.sideways(dx, dy), 1e-6)
        assertEquals(-580.0, correction.down(dx, dy), 1e-6)
    }

    @Test
    fun `an old track without a tilt doesn't change`() {
        val correction = PathCorrection.of(drifting(1.0, null))
        assertEquals(100.0, correction.sideways(100.0, 50.0), 1e-9)
        assertEquals(50.0, correction.down(100.0, 50.0), 1e-9)
    }

    @Test
    fun `gravity is averaged around the moment, and unknown far from it`() {
        val timeline = GravityTimeline()
        timeline.add(0L, 1.0, g, 0.0)
        timeline.add(100_000_000L, -1.0, g, 0.0)
        assertEquals(0.0, timeline.tiltAt(50_000_000L)!!.sidewaysDeg, 1e-9)
        assertNull(timeline.tiltAt(2_000_000_000L))
    }
}
