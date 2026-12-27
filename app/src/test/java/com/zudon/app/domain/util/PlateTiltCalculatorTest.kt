package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.PlateTilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos

class PlateTiltCalculatorTest {

    private fun cosDeg(deg: Double) = cos(Math.toRadians(deg))

    @Test
    fun `turned camera - the angle is read, height is not corrected`() {
        val tilt = PlateTiltCalculator.compute(width = 300 * cosDeg(20.0), height = 300.0)!!
        assertEquals(20.0, tilt.angleDeg, 1e-6)
        assertEquals(1.0, tilt.verticalFactor, 1e-9)
    }

    @Test
    fun `camera tilted up or down - vertical travel looks shorter`() {
        val tilt = PlateTiltCalculator.compute(width = 300.0, height = 300 * cosDeg(20.0))!!
        assertEquals(20.0, tilt.angleDeg, 1e-6)
        assertEquals(cosDeg(20.0), tilt.verticalFactor, 1e-9)
    }

    @Test
    fun `turned camera - only sideways travel looks shorter`() {
        val tilt = PlateTiltCalculator.compute(width = 300 * cosDeg(30.0), height = 300.0)!!
        assertEquals(0.866, tilt.horizontalFactor, 0.001)
        assertEquals(1.0, tilt.verticalFactor, 1e-9)
    }

    @Test
    fun `camera tilted up or down - sideways travel keeps its length`() {
        val tilt = PlateTiltCalculator.compute(width = 300.0, height = 300 * cosDeg(30.0))!!
        assertEquals(1.0, tilt.horizontalFactor, 1e-9)
    }

    @Test
    fun `turned and tilted - both factors together are the whole angle`() {
        // An outline whose longest axis lies slanted in the picture.
        val tilt = PlateTiltCalculator.compute(width = 300.0, height = 300 * cosDeg(30.0), rotationDeg = 40.0)!!
        assertTrue(tilt.verticalFactor < 0.99 && tilt.horizontalFactor < 0.99)
        assertEquals(cosDeg(tilt.angleDeg), tilt.verticalFactor * tilt.horizontalFactor, 1e-9)
    }

    @Test
    fun `square on or under 10 degrees is no tilt`() {
        assertNull(PlateTiltCalculator.compute(300.0, 300.0))
        assertNull(PlateTiltCalculator.compute(300 * cosDeg(9.0), 300.0))
        assertNull(PlateTiltCalculator.compute(0.0, 0.0))
    }

    @Test
    fun `heights are stretched back by the vertical factor`() {
        val flat = (0..30).map { BarPathSample(it * 33L, 0.0, 500.0 - it * 10.0) }
        val tilted = flat.map { it.copy(plateTilt = PlateTilt(20.0, 0.9)) }
        val plain = BarSignalBuilder.build(flat, 0.001)!!
        val corrected = BarSignalBuilder.build(tilted, 0.001)!!
        assertEquals(plain.heightM.last() / 0.9, corrected.heightM.last(), 1e-9)
        assertEquals(plain.velocityMs[15] / 0.9, corrected.velocityMs[15], 1e-9)
    }

    @Test
    fun `more than 15 degrees is estimated at worst, never hidden by the angle`() {
        fun level(from: ConfidenceLevel, deg: Double?) = MeasurementConfidenceCalculator.withTilt(from, deg)
        assertEquals(ConfidenceLevel.GREEN, level(ConfidenceLevel.GREEN, null))
        assertEquals(ConfidenceLevel.GREEN, level(ConfidenceLevel.GREEN, 15.0))
        assertEquals(ConfidenceLevel.AMBER, level(ConfidenceLevel.GREEN, 40.0))
        assertEquals(ConfidenceLevel.AMBER, level(ConfidenceLevel.AMBER, 40.0))
        assertEquals(ConfidenceLevel.RED, level(ConfidenceLevel.RED, 40.0))
    }
}
