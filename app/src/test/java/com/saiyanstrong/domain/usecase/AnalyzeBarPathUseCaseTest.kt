package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.VelocityZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyzeBarPathUseCaseTest {

    private val useCase = AnalyzeBarPathUseCase()

    // Bar moves up 0.4m over 0.5s at constant velocity — 0.8 m/s, squarely in Speed-Strength.
    // pixelsPerMeter = 1000. yPx decreases as the bar moves up (image Y grows downward).
    private val constantVelocitySamples = listOf(
        BarPathSample(0, 300.0, 500.0),
        BarPathSample(100, 300.0, 420.0),
        BarPathSample(200, 300.0, 340.0),
        BarPathSample(300, 300.0, 260.0),
        BarPathSample(400, 300.0, 180.0),
        BarPathSample(500, 300.0, 100.0)
    )

    @Test
    fun `constant velocity rep computes correct mean concentric velocity and zone`() {
        val result = useCase.execute(constantVelocitySamples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 500)
        assertEquals(0.8, result.meanConcentricVelocityMs, 0.001)
        assertEquals(VelocityZone.SPEED_STRENGTH, result.velocityZone)
    }

    @Test
    fun `constant velocity rep has matching peak velocity since there is no sticking point`() {
        val result = useCase.execute(constantVelocitySamples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 500)
        assertEquals(0.8, result.peakVelocityMs, 0.001)
    }

    @Test
    fun `power at constant velocity is nonzero — supporting the load against gravity still costs power`() {
        val result = useCase.execute(constantVelocitySamples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 500)
        val expectedPower = 100.0 * 9.81 * 0.8
        assertEquals(expectedPower, result.meanPowerWatts, 5.0)
        assertEquals(expectedPower, result.peakPowerWatts, 5.0)
    }

    @Test
    fun `range of motion matches the hand-computed vertical travel`() {
        val result = useCase.execute(constantVelocitySamples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 500)
        assertEquals(40.0, result.rangeOfMotionCm, 0.01) // (500-100)px / 1000 * 100
    }

    @Test
    fun `bar path deviation reflects horizontal drift, zero when the bar travels straight`() {
        val result = useCase.execute(constantVelocitySamples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 500)
        assertEquals(0.0, result.barPathDeviationCm, 0.001)
    }

    @Test
    fun `bar path deviation is nonzero when the bar drifts sideways`() {
        val driftingSamples = listOf(
            BarPathSample(0, 300.0, 500.0),
            BarPathSample(100, 310.0, 420.0),
            BarPathSample(200, 290.0, 340.0),
            BarPathSample(300, 300.0, 260.0)
        )
        val result = useCase.execute(driftingSamples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 300)
        assertEquals(2.0, result.barPathDeviationCm, 0.01) // 20px drift / 1000 * 100
    }

    @Test
    fun `peak velocity reflects the fastest instant, not the average, through a sticking point`() {
        // fast, slow, slow, fast — a real sticking-point profile. Displacements in meters per
        // 100ms interval: 0.10, 0.02, 0.02, 0.10 -> instantaneous velocities 1.0, 0.2, 0.2, 1.0
        val samples = listOf(
            BarPathSample(0, 0.0, 1000.0),
            BarPathSample(100, 0.0, 900.0),
            BarPathSample(200, 0.0, 880.0),
            BarPathSample(300, 0.0, 860.0),
            BarPathSample(400, 0.0, 760.0)
        )
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 400)
        assertEquals(1.0, result.peakVelocityMs, 0.001)
        assertTrue(
            "mean concentric velocity (${result.meanConcentricVelocityMs}) should be well below the peak (${result.peakVelocityMs})",
            result.meanConcentricVelocityMs < result.peakVelocityMs - 0.3
        )
    }

    @Test
    fun `depth-drift correction doubles apparent displacement when the marker shrinks to half size`() {
        // Marker shrinks from 40px to 20px baseline-to-frame diameter -- the bar moved farther
        // from the camera, so its real displacement (80px apparent) should be corrected up by
        // 2x (40/20), turning a raw 0.8 m/s reading into a corrected 1.6 m/s.
        val samples = listOf(
            BarPathSample(0, 300.0, 1000.0, apparentDiameterPx = 40.0),
            BarPathSample(100, 300.0, 920.0, apparentDiameterPx = 20.0)
        )
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 100)
        assertEquals(1.6, result.meanConcentricVelocityMs, 0.001)
    }

    @Test
    fun `depth-drift correction is a no-op when apparentDiameterPx is absent`() {
        // Same displacement as the constant-velocity fixture, but explicitly asserts the
        // no-diameter-data path reproduces the uncorrected 0.8 m/s exactly.
        val samples = listOf(
            BarPathSample(0, 300.0, 1000.0),
            BarPathSample(100, 300.0, 920.0)
        )
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 100)
        assertEquals(0.8, result.meanConcentricVelocityMs, 0.001)
    }

    @Test
    fun `dual-marker per-frame ppm is used directly for displacement conversion`() {
        // Sample 0's own ppm (1000) sets the baseline height; sample 1's ppm (500, meaning the
        // reference markers appeared closer together -- the bar is nearer the camera at that
        // instant) means the same 80px apparent displacement represents twice the real
        // distance: 80/500 = 0.16m instead of 80/1000 = 0.08m, over 0.1s -> 1.6 m/s.
        val samples = listOf(
            BarPathSample(0, 300.0, 1000.0, perFramePixelsPerMeter = 1000.0),
            BarPathSample(100, 300.0, 920.0, perFramePixelsPerMeter = 500.0)
        )
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 100)
        assertEquals(1.6, result.meanConcentricVelocityMs, 0.001)
    }

    @Test
    fun `dual-marker ppm takes priority over apparentDiameterPx -- never both corrections at once`() {
        // Same displacement as the diameter-correction test above, but this time the sample
        // ALSO carries a diameter that would imply a completely different (2x) correction if
        // the diameter-based path were used. perFramePixelsPerMeter must win outright, not blend.
        val samples = listOf(
            BarPathSample(0, 300.0, 1000.0, apparentDiameterPx = 40.0, perFramePixelsPerMeter = 1000.0),
            BarPathSample(100, 300.0, 920.0, apparentDiameterPx = 20.0, perFramePixelsPerMeter = 1000.0)
        )
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 100)
        // If the diameter path leaked in, this would be 1.6 (per the diameter test above).
        // With perFramePixelsPerMeter=1000 for both samples and no depth change, it's the plain 0.8.
        assertEquals(0.8, result.meanConcentricVelocityMs, 0.001)
    }

    @Test
    fun `image Y decreasing means the bar is moving up — positive velocity`() {
        val samples = listOf(BarPathSample(0, 0.0, 500.0), BarPathSample(100, 0.0, 400.0))
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 100)
        assertTrue(result.meanConcentricVelocityMs > 0.0)
    }

    @Test
    fun `image Y increasing means the bar is moving down — negative velocity`() {
        val samples = listOf(BarPathSample(0, 0.0, 400.0), BarPathSample(100, 0.0, 500.0))
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 100)
        assertTrue(result.meanConcentricVelocityMs < 0.0)
    }

    @Test
    fun `fewer than two samples in the window returns a safe zeroed result`() {
        val result = useCase.execute(
            listOf(BarPathSample(0, 0.0, 500.0)),
            pixelsPerMeter = 1000.0, massKg = 100.0, concentricStartMs = 0, concentricEndMs = 100
        )
        assertEquals(0.0, result.meanConcentricVelocityMs, 0.0001)
        assertEquals(VelocityZone.ABSOLUTE_STRENGTH, result.velocityZone)
    }

    @Test
    fun `SG smoothing tames a one-frame tracking-jitter spike that raw finite differences would not`() {
        // Constant 0.8 m/s trend (yPx decreasing 80 per 100ms), except sample 4 is jittered
        // 50px off-trend (simulated tracking noise) then sample 5 returns to the TRUE trend
        // value rather than compounding the error — exactly what one noisy tracked frame looks
        // like. A raw forward-difference would spike to 1.3 m/s on that single bad frame; with
        // enough samples for a real SG window (>=7), the local quadratic fit shouldn't chase it.
        val samples = listOf(
            BarPathSample(0, 300.0, 1000.0),
            BarPathSample(100, 300.0, 920.0),
            BarPathSample(200, 300.0, 840.0),
            BarPathSample(300, 300.0, 760.0),
            BarPathSample(400, 300.0, 630.0), // jitter: should be 680 on-trend
            BarPathSample(500, 300.0, 600.0), // back to the true trend value
            BarPathSample(600, 300.0, 520.0),
            BarPathSample(700, 300.0, 440.0),
            BarPathSample(800, 300.0, 360.0)
        )
        val result = useCase.execute(samples, pixelsPerMeter = 1000.0, massKg = 100.0, 0, 800)
        assertTrue("SG should meaningfully tame the raw 1.3 m/s spike, got ${result.peakVelocityMs}", result.peakVelocityMs < 1.1)
        assertTrue("smoothed peak should still be a sane, non-degenerate velocity, got ${result.peakVelocityMs}", result.peakVelocityMs > 0.7)
    }

    @Test
    fun `samples outside the concentric window are excluded`() {
        val result = useCase.execute(constantVelocitySamples, pixelsPerMeter = 1000.0, massKg = 100.0, concentricStartMs = 0, concentricEndMs = 200)
        // Only the first 3 samples (0, 100, 200ms) fall in the window — still constant velocity, same answer.
        assertEquals(0.8, result.meanConcentricVelocityMs, 0.001)
    }

    @Test
    fun `stabilised coordinates drive the physics while raw ones stay for the overlay`() {
        // Raw yPx includes a camera tilt adding 30px/frame of fake upward motion; stable yPx is the truth.
        val shaky = constantVelocitySamples.mapIndexed { i, s ->
            s.copy(yPx = s.yPx - 30.0 * i, stableYPx = s.yPx, stableXPx = s.xPx)
        }
        val result = useCase.execute(shaky, pixelsPerMeter = 1000.0, massKg = 100.0, concentricStartMs = 0, concentricEndMs = 500)
        assertEquals(0.8, result.meanConcentricVelocityMs, 0.001)
        val frames = useCase.trackFrames(shaky, 1000.0, 0, 500)
        assertEquals(shaky.last().yPx, frames.last().yPx, 1e-9)
    }

    @Test
    fun `interpolated frames are left out of the velocity peak`() {
        // Bar rises 1 px/frame for 30 frames, except a fast burst on frames 12..17. Flag the burst as
        // interpolated (the tracker lost the plate there): the peak must come from measured frames only.
        var y = 1000.0
        val samples = (0 until 30).map { i ->
            y -= if (i in 12..17) 8.0 else 1.0
            BarPathSample(timestampMs = i * 33L, xPx = 100.0, yPx = y, interpolated = i in 12..17)
        }
        val unflagged = samples.map { it.copy(interpolated = false) }

        val flaggedPeak = useCase.execute(samples, 1000.0, 100.0, 0, 1000).peakVelocityMs
        val unflaggedPeak = useCase.execute(unflagged, 1000.0, 100.0, 0, 1000).peakVelocityMs
        val measuredMax = useCase.trackFrames(samples, 1000.0, 0, 1000)
            .filterIndexed { i, _ -> !samples[i].interpolated }
            .maxOf { it.velocityMps }

        assertEquals(measuredMax, flaggedPeak, 1e-12)
        assertTrue("flagged $flaggedPeak vs unflagged $unflaggedPeak", flaggedPeak < unflaggedPeak)
    }
}
