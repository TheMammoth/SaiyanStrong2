package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos

/** Which way down belongs to which rep and where the lift ends, on drawn height curves (m, up positive). */
class LoweringTest {

    /** [seconds] long, from the height the curve is at to [to]; the same height = the bar stands still. */
    private class Move(val seconds: Double, val to: Double)

    private class Result(val liftFirst: Boolean, val reps: List<RepMetrics>)

    /** Starts at height 0, 30 frames per second, 1 px = 1 mm. */
    private fun analyse(vararg moves: Move): Result {
        val samples = ArrayList<BarPathSample>()
        var from = 0.0
        var startS = 0.0
        var frame = 0
        for (move in moves) {
            while (frame / 30.0 < startS + move.seconds) {
                val share = (frame / 30.0 - startS) / move.seconds
                val height = from + (move.to - from) * (1 - cos(PI * share)) / 2
                samples += BarPathSample(timestampMs = frame * 1000L / 30, xPx = 300.0, yPx = 900.0 - height * 1000)
                frame++
            }
            startS += move.seconds
            from = move.to
        }
        val signal = BarSignalBuilder.build(samples, metersPerPixel = 0.001)!!
        val detection = VideoRepDetector.detect(signal)
        return Result(detection.concentricFirst, RepMetricsCalculator.compute(signal, detection))
    }

    private fun assertLowering(rep: RepMetrics, startMs: Double, durationMs: Double) {
        assertEquals("start", startMs, rep.eccentricStartMs!!.toDouble(), 120.0)
        assertEquals("duration", durationMs, rep.eccentricDurationMs!!.toDouble(), 200.0)
    }

    @Test
    fun `bench - out of the rack goes up 11 cm, the lowering still comes before each lift`() {
        val result = analyse(
            Move(1.0, 0.0), Move(1.0, 0.11), Move(1.0, 0.11),
            Move(1.2, -0.21), Move(1.0, 0.11), Move(0.5, 0.11),
            Move(0.6, -0.21), Move(1.0, 0.11), Move(1.0, 0.11),
            Move(1.0, 0.0), Move(1.0, 0.0), // back in the rack
        )
        assertFalse(result.liftFirst)
        assertEquals(2, result.reps.size)
        assertLowering(result.reps[0], startMs = 3000.0, durationMs = 1200.0)
        assertLowering(result.reps[1], startMs = 5700.0, durationMs = 600.0)
        result.reps.forEach { assertTrue(it.eccentricEndMs!! <= it.liftOffMs) }
    }

    @Test
    fun `bench - the bar settles 3 cm after the rack, the wait after it isn't lowering`() {
        val result = analyse(
            Move(1.0, 0.0), Move(1.0, 0.14), Move(0.4, 0.11), Move(1.5, 0.11),
            Move(1.2, -0.21), Move(1.0, 0.11), Move(1.0, 0.11),
        )
        assertFalse(result.liftFirst)
        assertLowering(result.reps.single(), startMs = 3900.0, durationMs = 1200.0)
    }

    @Test
    fun `touch and go - the floor is the chest, not the lockout before a fast lowering`() {
        for (seconds in listOf(0.3, 0.4, 0.5)) {
            val lowerAndLift = arrayOf(Move(seconds, -0.25), Move(0.8, 0.0))
            val result = analyse(
                Move(1.0, 0.0), Move(1.0, -0.25), Move(0.8, 0.0), *lowerAndLift, *lowerAndLift, *lowerAndLift, Move(1.0, 0.0),
            )
            assertEquals("lowering of $seconds s", 4, result.reps.size)
            result.reps.forEach { assertEquals("lowering of $seconds s", 25.0, it.romCm, 1.5) }
        }
    }

    @Test
    fun `a pause at the chest is the floor`() {
        val rep = analyse(Move(1.0, 0.0), Move(1.0, -0.3), Move(1.0, -0.3), Move(1.0, 0.0), Move(1.0, 0.0)).reps.single()
        assertEquals(30.0, rep.romCm, 1.0)
    }

    @Test
    fun `squat - out of the rack goes up 2 cm`() {
        val result = analyse(
            Move(1.0, 0.0), Move(0.5, 0.02), Move(1.0, 0.02),
            Move(1.2, -0.43), Move(1.0, 0.02), Move(0.5, 0.02),
            Move(1.2, -0.43), Move(1.0, 0.02), Move(0.5, 0.02),
        )
        assertFalse(result.liftFirst)
        assertEquals(2, result.reps.size)
        assertLowering(result.reps[0], startMs = 2500.0, durationMs = 1200.0)
        assertLowering(result.reps[1], startMs = 5200.0, durationMs = 1200.0)
    }

    @Test
    fun `squat - standing still for 3 s 4 cm below the top isn't lowering`() {
        val result = analyse(
            Move(1.0, 0.0), Move(0.5, -0.04), Move(3.0, -0.04), Move(1.3, -0.60), Move(1.2, 0.0), Move(1.0, 0.0),
        )
        assertFalse(result.liftFirst)
        assertLowering(result.reps.single(), startMs = 4500.0, durationMs = 1300.0)
    }

    @Test
    fun `a pause halfway down is part of the lowering`() {
        val result = analyse(
            Move(1.0, 0.0), Move(0.6, -0.22), Move(0.5, -0.22), Move(0.6, -0.45), Move(1.0, 0.0), Move(1.0, 0.0),
        )
        assertFalse(result.liftFirst)
        assertLowering(result.reps.single(), startMs = 1000.0, durationMs = 1700.0)
    }

    @Test
    fun `deadlift - the lowering comes after the lift`() {
        val result = analyse(Move(1.0, 0.0), Move(1.0, 0.5), Move(1.0, 0.5), Move(0.8, 0.0), Move(0.5, 0.0))
        assertTrue(result.liftFirst)
        assertLowering(result.reps.single(), startMs = 3000.0, durationMs = 800.0)
    }

    @Test
    fun `deadlift - the track drops 6 cm at the end of the clip, the lowering still ends on the floor`() {
        val result = analyse(
            Move(1.0, 0.0), Move(1.0, 0.5), Move(1.0, 0.5), Move(1.3, 0.0), Move(3.0, 0.0), Move(0.2, -0.06),
        )
        assertTrue(result.liftFirst)
        assertLowering(result.reps.single(), startMs = 3000.0, durationMs = 1300.0)
    }

    @Test
    fun `a slow lockout is not part of the lift and no sticking point`() {
        val rep = analyse(
            Move(1.0, 0.0), Move(1.0, 0.47), Move(1.5, 0.5), Move(1.0, 0.5), Move(0.8, 0.0), Move(0.5, 0.0),
        ).reps.single()
        assertEquals(2000.0, rep.concentricEndMs.toDouble(), 100.0)
        assertEquals(47.0, rep.romCm, 1.0)
        assertNull(rep.stickingPoint)
    }

    @Test
    fun `a grind that nearly stops and goes on is one lift`() {
        val rep = analyse(
            Move(1.0, 0.0), Move(0.8, 0.3), Move(0.6, 0.31), Move(0.8, 0.5), Move(1.0, 0.5), Move(0.8, 0.0), Move(0.5, 0.0),
        ).reps.single()
        assertEquals(3200.0, rep.concentricEndMs.toDouble(), 100.0)
        assertEquals(50.0, rep.romCm, 1.0)
        assertEquals(30.5, rep.stickingPoint!!.heightCm, 2.0)
    }

    @Test
    fun `deadlift with a second rep - each lift keeps the lowering after it`() {
        val result = analyse(
            Move(1.0, 0.0), Move(1.0, 0.5), Move(0.5, 0.5), Move(0.8, 0.0),
            Move(1.0, 0.5), Move(0.5, 0.5), Move(0.8, 0.0), Move(0.5, 0.0),
        )
        assertTrue(result.liftFirst)
        assertEquals(2, result.reps.size)
        assertLowering(result.reps[0], startMs = 2500.0, durationMs = 800.0)
        assertLowering(result.reps[1], startMs = 4800.0, durationMs = 800.0)
        assertTrue(result.reps[0].eccentricEndMs!! <= result.reps[1].liftOffMs)
    }

    @Test
    fun `overhead press - the lowering comes after the lift`() {
        val result = analyse(
            Move(1.0, 0.0), Move(0.5, 0.05), Move(1.0, 0.05),
            Move(1.2, 0.65), Move(0.5, 0.65), Move(1.0, 0.05), Move(0.5, 0.05), Move(0.5, 0.0), Move(1.0, 0.0),
        )
        assertTrue(result.liftFirst)
        assertLowering(result.reps.single(), startMs = 4200.0, durationMs = 1000.0)
    }

    @Test
    fun `a clip that starts at the bottom - after the lift, and putting the bar back is no lowering`() {
        val result = analyse(
            Move(0.5, 0.0), Move(1.0, 0.32), Move(0.5, 0.32), Move(0.8, 0.0),
            Move(1.0, 0.32), Move(0.5, 0.32), Move(0.8, 0.21), Move(1.0, 0.21),
        )
        assertTrue(result.liftFirst)
        assertEquals(2, result.reps.size)
        assertLowering(result.reps[0], startMs = 2000.0, durationMs = 800.0)
        assertNull(result.reps[1].eccentricStartMs)
        assertNull(result.reps[1].eccentricDurationMs)
        assertNull(result.reps[1].peakEccentricVelocityMs)
    }
}
