package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.PlateTilt
import com.saiyanstrong.domain.usecase.AnalyzeBarPathUseCase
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

    @Test
    fun `gravity is averaged around the moment, and unknown far from it`() {
        val timeline = GravityTimeline()
        timeline.add(0L, 1.0, g, 0.0)
        timeline.add(100_000_000L, -1.0, g, 0.0)
        assertEquals(0.0, timeline.tiltAt(50_000_000L)!!.sidewaysDeg, 1e-9)
        assertNull(timeline.tiltAt(2_000_000_000L))
    }
}
