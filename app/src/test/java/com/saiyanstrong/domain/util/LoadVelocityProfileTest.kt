package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadVelocityProfileTest {

    private fun p(load: Double, v: Double) = LoadVelocityPoint(load, v)

    @Test
    fun `perfect line fits with R2 1 and e1RM where it reaches the MVT`() {
        // v = 1.0 - 0.004 × load → reaches 0.20 m/s at 200 kg.
        val points = listOf(p(100.0, 0.6), p(120.0, 0.52), p(140.0, 0.44), p(160.0, 0.36))
        val r = LoadVelocityProfile.estimate(points, 0.20) as ProfileResult.Estimate
        assertEquals(-0.004, r.fit.slope, 1e-9)
        assertEquals(1.0, r.fit.intercept, 1e-9)
        assertEquals(1.0, r.fit.r2, 1e-9)
        assertEquals(200.0, r.e1rmKg, 1e-6)
        assertEquals(0.0, r.standardErrorKg, 1e-9)
    }

    @Test
    fun `needs four loads at least 10 percent apart`() {
        assertEquals(2, LoadVelocityProfile.spreadLoadCount(listOf(p(100.0, 0.5), p(105.0, 0.45), p(110.0, 0.4))))
        assertEquals(3, LoadVelocityProfile.spreadLoadCount(listOf(p(100.0, 0.5), p(110.0, 0.45), p(121.0, 0.4))))
        val three = listOf(p(100.0, 0.5), p(110.0, 0.45), p(121.0, 0.4))
        assertEquals(ProfileResult.NeedsMoreLoads, LoadVelocityProfile.estimate(three, 0.2))
        assertEquals(ProfileResult.NeedsMoreLoads, LoadVelocityProfile.estimate(three + p(125.0, 0.38), 0.2))
        assertTrue(LoadVelocityProfile.estimate(three + p(134.0, 0.35), 0.2) is ProfileResult.Estimate)
    }

    @Test
    fun `scatter gives a standard error and a rough label below R2 0_8`() {
        val points = listOf(p(100.0, 0.62), p(100.0, 0.50), p(120.0, 0.40), p(120.0, 0.55), p(140.0, 0.38), p(140.0, 0.47), p(160.0, 0.30), p(160.0, 0.42))
        val r = LoadVelocityProfile.estimate(points, 0.20) as ProfileResult.Estimate
        assertTrue(r.standardErrorKg > 0)
        assertTrue(r.rough)
    }

    @Test
    fun `heavier faster gives no estimate`() {
        val r = LoadVelocityProfile.estimate(listOf(p(100.0, 0.3), p(120.0, 0.4), p(140.0, 0.5), p(160.0, 0.6)), 0.2)
        assertTrue(r is ProfileResult.NoSlope)
    }

    @Test
    fun `learned MVT is the median of RPE 10 singles`() {
        assertEquals(0.17, LoadVelocityProfile.learnedMvt(listOf(0.20, 0.15, 0.17))!!, 1e-9)
        assertEquals(0.16, LoadVelocityProfile.learnedMvt(listOf(0.15, 0.17))!!, 1e-9)
        assertNull(LoadVelocityProfile.learnedMvt(emptyList()))
    }

    @Test
    fun `lift names map to MVT lifts`() {
        assertEquals(MvtLift.SQUAT, MvtLift.of("Squat (Barbell)"))
        assertEquals(MvtLift.DEADLIFT, MvtLift.of("Deadlift"))
        assertNull(MvtLift.of("Romanian Deadlift (Barbell)"))
        assertEquals(MvtLift.OVERHEAD_PRESS, MvtLift.of("Overhead Press (Barbell)"))
    }
}
