package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Test

class MeasurementConfidenceTest {

    private val width = 1000
    private val height = 2000

    private fun translation(dx: Double, dy: Double) = doubleArrayOf(1.0, 0.0, dx, 0.0, 1.0, dy, 0.0, 0.0, 1.0)

    private fun sample(t: Long, dx: Double = 0.0, accepted: Boolean = true, lost: Boolean = false, inliers: Int = 200) =
        BarPathSample(
            t, 0.0, 0.0, interpolated = lost, homography = translation(dx, 0.0),
            homographyAccepted = accepted, inliers = inliers
        )

    private fun rep(liftOff: Long, end: Long) = RepMetrics(
        liftOffMs = liftOff, concentricEndMs = end, romCm = 50.0, fullLockoutCm = 50.0,
        meanConcentricVelocityMs = 0.3, peakVelocity = VelocityAtHeight(0.4, 20.0, liftOff + 100),
        stickingPoint = null, secondPeak = null, driftMinCm = 0.0, driftMaxCm = 0.0,
        eccentricDurationMs = null, peakEccentricVelocityMs = null, series = emptyList()
    )

    private val reps = listOf(rep(liftOff = 1000, end = 2000))

    @Test
    fun stillCameraIsGreen() {
        val samples = (0..30).map { sample(it * 100L) }
        val c = MeasurementConfidenceCalculator.compute(samples, reps, width, height)
        assertEquals(ConfidenceLevel.GREEN, c.level)
        assertEquals(0.0, c.camShiftPct, 1e-9)
        assertEquals(0.0, c.rejectedFrac, 1e-9)
        assertEquals(200, c.medianInliers)
    }

    @Test
    fun unsurePlateIsAmber() {
        val samples = (0..30).map { sample(it * 100L).copy(plateUnsure = true) }
        val c = MeasurementConfidenceCalculator.compute(samples, reps, width, height)
        assertEquals(ConfidenceLevel.AMBER, c.level)
        assertEquals(true, c.plateUnsure)
    }

    @Test
    fun twoWaysThatDifferAreAmber() {
        // 1 px = 1 mm. The other way is always 8 px beside this one; in the lift it goes 40 px further for [frames] frames.
        fun level(frames: Int) = (0..30).map { i ->
            sample(i * 100L).copy(otherXPx = 8.0, otherYPx = if (i in 12 until 12 + frames) 40.0 else 0.0)
        }.let { MeasurementConfidenceCalculator.compute(it, reps, width, height, metersPerPixel = 0.001) }
        assertEquals(ConfidenceLevel.GREEN, level(frames = 0).level)
        assertEquals(ConfidenceLevel.AMBER, level(frames = 3).level)
        assertEquals(true, level(frames = 3).waysDiffer)
    }

    @Test
    fun smallShakeIsAmber() {
        // 30 px of 1000 = 3% shift.
        val samples = (0..30).map { sample(it * 100L, dx = if (it == 15) 30.0 else 0.0) }
        val c = MeasurementConfidenceCalculator.compute(samples, reps, width, height)
        assertEquals(3.0, c.camShiftPct, 1e-9)
        assertEquals(ConfidenceLevel.AMBER, c.level)
    }

    @Test
    fun bigShiftOrManyRejectsIsRed() {
        val shifted = (0..30).map { sample(it * 100L, dx = if (it == 15) 90.0 else 0.0) }
        assertEquals(ConfidenceLevel.RED, MeasurementConfidenceCalculator.compute(shifted, reps, width, height).level)
        // 3 of 11 lift frames rejected → 27%.
        val rejected = (0..30).map { sample(it * 100L, accepted = it !in 12..14) }
        assertEquals(ConfidenceLevel.RED, MeasurementConfidenceCalculator.compute(rejected, reps, width, height).level)
    }

    @Test
    fun fewInliersIsRedEvenWithSmallShift() {
        val samples = (0..30).map { sample(it * 100L, dx = if (it == 15) 30.0 else 0.0, inliers = 40) }
        assertEquals(ConfidenceLevel.RED, MeasurementConfidenceCalculator.compute(samples, reps, width, height).level)
    }

    @Test
    fun onlyTheLiftWindowCounts() {
        // Shake and LOST frames before lift-off (1 s) and after the rep don't count.
        val samples = (0..30).map { i ->
            val t = i * 100L
            sample(t, dx = if (t < 1000 || t > 2000) 300.0 else 0.0, lost = t < 1000)
        }
        assertEquals(ConfidenceLevel.GREEN, MeasurementConfidenceCalculator.compute(samples, reps, width, height).level)
    }

    @Test
    fun loweringBeforeLiftOffDoesNotCount() {
        // Squat/bench: the lowering (0.2–1 s) comes before lift-off (1 s); shake there doesn't count.
        val squat = listOf(rep(liftOff = 1000, end = 2000).copy(eccentricStartMs = 200, eccentricDurationMs = 800))
        val samples = (0..30).map { i -> sample(i * 100L, dx = if (i * 100L < 1000) 300.0 else 0.0) }
        assertEquals(ConfidenceLevel.GREEN, MeasurementConfidenceCalculator.compute(samples, squat, width, height).level)
    }

    @Test
    fun rejectedHomographyShiftIsIgnored() {
        val samples = (0..30).map { sample(it * 100L, dx = if (it == 15) 500.0 else 0.0, accepted = it != 15) }
        val c = MeasurementConfidenceCalculator.compute(samples, reps, width, height)
        assertEquals(0.0, c.camShiftPct, 1e-9)
        assertEquals(1.0 / 11, c.rejectedFrac, 1e-9)
    }

    @Test
    fun levelThresholds() {
        assertEquals(ConfidenceLevel.GREEN, MeasurementConfidenceCalculator.level(0.99, 0.0, 0))
        assertEquals(ConfidenceLevel.AMBER, MeasurementConfidenceCalculator.level(1.0, 0.0, 60))
        assertEquals(ConfidenceLevel.AMBER, MeasurementConfidenceCalculator.level(0.5, 0.05, 60))
        assertEquals(ConfidenceLevel.RED, MeasurementConfidenceCalculator.level(7.99, 0.10, 100))
        assertEquals(ConfidenceLevel.RED, MeasurementConfidenceCalculator.level(8.0, 0.0, 100))
        assertEquals(ConfidenceLevel.RED, MeasurementConfidenceCalculator.level(2.0, 0.0, 59))
    }

    @Test
    fun metricRules() {
        assertEquals(MetricDisplay.Shown(false), metricDisplay(MetricKind.PATH, ConfidenceLevel.RED))
        assertEquals(MetricDisplay.Shown(false), metricDisplay(MetricKind.VELOCITY, ConfidenceLevel.GREEN))
        assertEquals(MetricDisplay.Shown(true), metricDisplay(MetricKind.HEIGHT, ConfidenceLevel.AMBER))
        assertEquals(MetricDisplay.Hidden(REASON_PHONE_MOVED), metricDisplay(MetricKind.VELOCITY, ConfidenceLevel.RED))
        assertEquals(MetricDisplay.Hidden(REASON_NEEDS_VELOCITY), metricDisplay(MetricKind.POWER, ConfidenceLevel.RED))
        assertEquals(
            MetricDisplay.Hidden(REASON_NEEDS_WEIGHT),
            metricDisplay(MetricKind.POWER, ConfidenceLevel.GREEN, hasWeight = false)
        )
    }
}
