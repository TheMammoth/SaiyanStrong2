package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.driftDirection
import com.zudon.app.domain.usecase.AnalyzeVideoSetUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The offline video pipeline (metres → uniform grid → SG → rep detection → metrics) on synthetic
 * tracks with a known answer. 1 px = 1 mm (metersPerPixel 0.001); image y grows DOWN.
 */
class VideoRepPipelineTest {

    /** A motion segment: [durationS] long, height (m) and x (m) as functions of u in 0..1. */
    private class Segment(val durationS: Double, val height: (Double) -> Double, val x: (Double) -> Double = { 0.0 })

    private fun still(s: Double, h: Double, x: Double = 0.0) = Segment(s, { h }, { x })
    private fun cosine(s: Double, from: Double, to: Double, x: (Double) -> Double = { 0.0 }) =
        Segment(s, { u -> from + (to - from) * (1 - cos(PI * u)) / 2 }, x)

    /** Samples at uneven 33/34 ms gaps, optional ±[noiseMm] deterministic jitter. */
    private fun track(segments: List<Segment>, noiseMm: Double = 0.0): List<BarPathSample> {
        val total = segments.sumOf { it.durationS }
        val out = ArrayList<BarPathSample>()
        var tMs = 0L
        var i = 0
        while (tMs / 1000.0 <= total) {
            var local = tMs / 1000.0
            var seg = segments.first()
            for (s in segments) { seg = s; if (local <= s.durationS) break; local -= s.durationS }
            val u = (local / seg.durationS).coerceIn(0.0, 1.0)
            val jitter = noiseMm * sin(i * 12.9898 + 78.233 * i * i % 7)
            val y = 500.0 - seg.height(u) * 1000.0 + jitter
            val x = 300.0 + seg.x(u) * 1000.0
            out += BarPathSample(tMs, x, y, stableXPx = x, stableYPx = y)
            tMs += if (i++ % 2 == 0) 33 else 34
        }
        return out
    }

    private fun signal(samples: List<BarPathSample>) = BarSignalBuilder.build(samples, metersPerPixel = 0.001)!!

    private val deadlift = listOf(still(1.0, 0.0)) + List(3) {
        listOf(cosine(1.0, 0.0, 0.5), still(0.5, 0.5), cosine(0.8, 0.5, 0.0), still(0.7, 0.0))
    }.flatten()

    private val squat = listOf(still(1.0, 0.0)) + List(2) {
        listOf(cosine(1.2, 0.0, -0.45), cosine(1.0, -0.45, 0.0), still(0.5, 0.0))
    }.flatten()

    @Test
    fun `signal is up positive, uniform, and LOST points are interpolated over`() {
        val samples = track(listOf(still(0.3, 0.0), cosine(1.0, 0.0, 0.3), still(0.3, 0.3))).toMutableList()
        val lostIndex = samples.size / 2
        samples[lostIndex] = samples[lostIndex].copy(yPx = 0.0, stableYPx = 0.0, interpolated = true)
        val s = signal(samples)
        assertEquals(33.5, s.intervalMs, 0.01)
        (1 until s.size).forEach { assertEquals(s.intervalMs, s.tMs[it] - s.tMs[it - 1], 1e-9) }
        assertEquals(0.3, s.heightM.last(), 0.003)            // rose 300 px = 0.3 m, UP positive
        assertTrue(s.heightM.all { it < 0.31 })               // the wild LOST point left no spike
        assertTrue(s.velocityMs.max() in 0.42..0.52)          // 0.3·π/2 / 1 s = 0.47 m/s
    }

    @Test
    fun `SG window is about 0_3 s and always odd`() {
        assertEquals(9, BarSignalBuilder.sgWindow(1000.0 / 30))
        assertEquals(19, BarSignalBuilder.sgWindow(1000.0 / 60))
        assertEquals(5, BarSignalBuilder.sgWindow(100.0))
        assertEquals(5, BarSignalBuilder.sgWindow(1000.0 / 30, BarSignalBuilder.LIGHT_SG_WINDOW_SECONDS))
        assertEquals(9, BarSignalBuilder.sgWindow(1000.0 / 60, BarSignalBuilder.LIGHT_SG_WINDOW_SECONDS))
    }

    @Test
    fun `deadlift - three reps, lowering after each lift, metrics match the motion`() {
        val s = signal(track(deadlift))
        val detection = VideoRepDetector.detect(s)
        assertTrue(detection.concentricFirst)
        assertEquals(3, detection.reps.size)
        val m = RepMetricsCalculator.compute(s, detection)
        m.forEachIndexed { i, rep ->
            val liftStartMs = 1000.0 + i * 3000.0
            // Lift-off = the last still sample before the peak velocity: right at the lift's start.
            assertEquals(liftStartMs, rep.liftOffMs.toDouble(), 60.0)
            assertEquals(50.0, rep.romCm, 1.5)
            assertEquals(50.0, rep.fullLockoutCm, 1.0)
            assertEquals(0.785, rep.peakVelocity.velocityMs, 0.05)  // 0.5·π/2 per s
            assertEquals(25.0, rep.peakVelocity.heightCm, 3.0)
            assertTrue(rep.meanConcentricVelocityMs in 0.45..0.6)
            assertEquals(rep.romCm / 100.0 / ((rep.concentricEndMs - rep.liftOffMs) / 1000.0), rep.meanConcentricVelocityMs, 1e-3)  // stored ms are rounded
            assertNull("a smooth single hump has no sticking point", rep.stickingPoint)
            assertNotNull(rep.eccentricDurationMs)
            assertEquals(800.0, rep.eccentricDurationMs!!.toDouble(), 200.0)
            assertEquals(0.98, rep.peakEccentricVelocityMs!!, 0.08)  // 0.5·π/2 / 0.8 s
        }
    }

    @Test
    fun `squat - lowering comes before each lift and the floor is the bottom`() {
        val s = signal(track(squat))
        val detection = VideoRepDetector.detect(s)
        assertFalse(detection.concentricFirst)
        assertEquals(2, detection.reps.size)
        RepMetricsCalculator.compute(s, detection).forEach { rep ->
            assertEquals(45.0, rep.romCm, 1.5)
            assertEquals(1200.0, rep.eccentricDurationMs!!.toDouble(), 250.0)
            assertTrue(rep.series.first().tMs < rep.liftOffMs - 1000)  // stored series covers the descent
        }
    }

    @Test
    fun `noise-floor calibration - jittery stationary start doesn't fake a lift-off`() {
        val s = signal(track(listOf(still(1.5, 0.0), cosine(1.0, 0.0, 0.5), still(0.5, 0.5)), noiseMm = 1.5))
        val detection = VideoRepDetector.detect(s)
        assertTrue(detection.calibration.stationaryEndIndex > 0)
        assertTrue(detection.calibration.liftOffThresholdM >= VideoRepDetector.MIN_LIFT_OFF_M)
        assertEquals(1, detection.reps.size)
        val liftOffMs = s.tMs[detection.reps.single().liftOffIndex]
        assertTrue("lift-off $liftOffMs before the real lift", liftOffMs >= 1440.0)
        assertTrue(liftOffMs < 1600.0)
    }

    @Test
    fun `noise alone is not a rep`() {
        val s = signal(track(listOf(still(3.0, 0.0)), noiseMm = 2.0))
        assertTrue(VideoRepDetector.detect(s).reps.isEmpty())
    }

    @Test
    fun `sticking point and second peak in a two-hump concentric`() {
        // Velocity with a dip at 40% of the lift; height = its integral (fine-step trapezoid).
        val duration = 1.4
        fun v(t: Double) = 0.8 * sin(PI * t / duration) * (1 - 0.6 * exp(-((t - 0.56) / 0.1).let { it * it }))
        val steps = 2000
        val heights = DoubleArray(steps + 1)
        for (k in 1..steps) {
            val dt = duration / steps
            heights[k] = heights[k - 1] + (v((k - 1) * dt) + v(k * dt)) / 2 * dt
        }
        val lift = Segment(duration, { u -> heights[(u * steps).toInt().coerceIn(0, steps)] })
        val top = heights.last()
        val s = signal(track(listOf(still(1.0, 0.0), lift, still(0.6, top))))
        val rep = RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
        assertNotNull(rep.stickingPoint)
        val sticking = rep.stickingPoint!!
        val second = rep.secondPeak!!
        assertTrue(sticking.velocityMs < rep.peakVelocity.velocityMs - 0.1)
        assertTrue(second.velocityMs > sticking.velocityMs + 0.1)
        assertTrue(sticking.heightCm < second.heightCm)
        // True dip ≈ 0.56 s in; the height there ≈ heights at 0.4 of the samples.
        assertEquals(heights[(0.56 / duration * steps).toInt()] * 100, sticking.heightCm, 3.0)
    }

    @Test
    fun `horizontal drift relative to lift-off and its body direction`() {
        val segments = listOf(still(1.0, 0.0), cosine(1.0, 0.0, 0.5) { u -> -0.03 * u }, still(0.5, 0.5, x = -0.03))
        val s = signal(track(segments))
        val rep = RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
        assertEquals(-3.0, rep.driftMinCm, 0.4)
        assertEquals(0.0, rep.driftMaxCm, 0.3)
        assertEquals("towards the body", driftDirection(rep.driftMinCm, lifterFacesRight = true))
        assertEquals("away from the body", driftDirection(rep.driftMinCm, lifterFacesRight = false))
    }

    @Test
    fun `use case - power and summary come from the same signal`() {
        val reps = AnalyzeVideoSetUseCase().execute(track(deadlift), metersPerPixel = 0.001, massKg = 100.0)
        assertEquals(3, reps.size)
        reps.forEach { r ->
            val a = r.analysis
            assertEquals(a.metrics!!.romCm, a.rangeOfMotionCm, 1e-9)
            // Peak power ≈ m·g·v_peak (+ the acceleration term early in the lift).
            assertTrue(a.peakPowerWatts in 600.0..1100.0)
            assertTrue(abs(a.barPathDeviationCm) < 0.5)
        }
    }

    @Test
    fun `long setup with wiggles - lift-off is found walking back from the peak, not in the setup`() {
        // 22778-style: bar on the floor, then ~6 s of setup (rocking the bar, pulling the slack out —
        // 1–2.5 cm moves) before the real pull starts at 7.0 s.
        val setup = listOf(
            still(1.0, 0.0), cosine(0.4, 0.0, 0.015), cosine(0.4, 0.015, 0.0), still(1.0, 0.0),
            cosine(0.3, 0.0, 0.025), still(0.6, 0.025), cosine(0.3, 0.025, 0.0), still(1.5, 0.0),
            cosine(0.25, 0.0, 0.01), still(0.25, 0.01),
        )
        val pullStartMs = setup.sumOf { it.durationS } * 1000
        val s = signal(track(setup + listOf(cosine(2.0, 0.01, 0.58), still(0.6, 0.58)), noiseMm = 0.8))
        val detection = VideoRepDetector.detect(s)
        assertEquals(1, detection.reps.size)
        val rep = detection.reps.single()
        val liftOffMs = s.tMs[rep.liftOffIndex]
        assertTrue("lift-off $liftOffMs ms is in the setup (pull starts at $pullStartMs ms)", liftOffMs >= pullStartMs - 100)
        assertTrue("lift-off $liftOffMs ms is late", liftOffMs <= pullStartMs + 300)
        // Floor = median of the 0.5 s before lift-off: the 1 cm slack-pull hold.
        assertEquals(0.01, rep.floorM, 0.003)
        val metrics = RepMetricsCalculator.compute(s, detection).single()
        assertEquals(57.0, metrics.romCm, 1.5)
    }

    @Test
    fun `a dip under 5 percent of the first peak is no sticking point and no second peak`() {
        val duration = 1.4
        fun v(t: Double) = 0.6 * sin(PI * t / duration) * (1 - 0.03 * exp(-((t - 0.6) / 0.08).let { it * it }))
        val steps = 2000
        val heights = DoubleArray(steps + 1)
        for (k in 1..steps) {
            val dt = duration / steps
            heights[k] = heights[k - 1] + (v((k - 1) * dt) + v(k * dt)) / 2 * dt
        }
        val lift = Segment(duration, { u -> heights[(u * steps).toInt().coerceIn(0, steps)] })
        val s = signal(track(listOf(still(1.0, 0.0), lift, still(0.6, heights.last()))))
        val rep = RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
        assertNull(rep.stickingPoint)
        assertNull(rep.secondPeak)
    }

    @Test
    fun `sticking point search starts after the first velocity peak, second peak after the sticking point`() {
        // Velocity samples: ripple at lift-off (0.10), first peak 0.40, dip 0.25, second peak 0.35, slows to the top.
        val v = doubleArrayOf(0.0, 0.10, 0.08, 0.2, 0.40, 0.33, 0.25, 0.30, 0.35, 0.2, 0.02)
        val sticking = RepMetricsCalculator.stickingPoint(v, liftOff = 0, concentricEnd = 10)
        assertEquals(6, sticking)
        // A slow-down to the top with no dip has no sticking point.
        assertNull(RepMetricsCalculator.stickingPoint(doubleArrayOf(0.0, 0.2, 0.4, 0.3, 0.2, 0.1, 0.02), 0, 6))
    }

    @Test
    fun `the slow end at lockout is no sticking point`() {
        // Nearly stands still at the top, then creeps on a little: too small a rise.
        assertNull(RepMetricsCalculator.stickingPoint(doubleArrayOf(0.0, 0.2, 0.36, 0.3, 0.15, 0.06, 0.08, 0.04), 0, 7))
        // Rises by enough, but stays under 30% of the peak.
        assertNull(RepMetricsCalculator.stickingPoint(doubleArrayOf(0.0, 0.5, 1.0, 0.6, 0.3, 0.1, 0.25, 0.04), 0, 7))
        // A real slow place before it still counts, although the end is slower.
        assertEquals(4, RepMetricsCalculator.stickingPoint(doubleArrayOf(0.0, 0.2, 0.36, 0.32, 0.29, 0.34, 0.2, 0.06, 0.08, 0.04), 0, 9))
    }

    @Test
    fun `a real grind still has a sticking point`() {
        val v = doubleArrayOf(0.0, 0.15, 0.30, 0.2, 0.1, 0.05, 0.08, 0.15, 0.1, 0.03)
        assertEquals(5, RepMetricsCalculator.stickingPoint(v, liftOff = 0, concentricEnd = 9))
    }

    @Test
    fun `chart markers sit on the exact series samples`() {
        val s = signal(track(listOf(still(1.0, 0.0), cosine(1.0, 0.0, 0.5), still(0.5, 0.5))))
        val rep = RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
        val p = rep.peakVelocity
        val sample = rep.series.single { it.tMs == p.tMs }
        assertEquals(sample.velocityMs, p.velocityMs, 1e-12)
        assertEquals(sample.heightM * 100, p.heightCm, 1e-9)
    }

    @Test
    fun `22778-style - a glitch in the first half second is not the rep, the real pull at 7 s is`() {
        // Bar on the floor, a tracking glitch at 0.4–0.9 s (path jumps far off-screen), then the
        // real 57 cm pull at 7 s. The tap frame (3 s) is the most confident one.
        val raw = track(listOf(still(7.0, 0.0), cosine(2.1, 0.0, 0.57), still(1.0, 0.57)), noiseMm = 0.5)
        val samples = raw.map { s ->
            when {
                s.timestampMs in 400..900 -> s.copy(yPx = -3000.0, stableYPx = -3000.0, confidence = 0.6)
                s.timestampMs in 2990..3020 -> s.copy(confidence = 1.0)
                else -> s.copy(confidence = 0.9)
            }
        }
        val useCase = AnalyzeVideoSetUseCase()
        val cleaned = useCase.cleanTrack(samples, metersPerPixel = 0.001)
        assertTrue(cleaned.filter { it.timestampMs in 400..900 }.all { it.interpolated })
        val reps = useCase.execute(cleaned, metersPerPixel = 0.001, massKg = 100.0)
        assertEquals(1, reps.size)
        val m = reps.single().analysis.metrics!!
        assertEquals(7000.0, m.liftOffMs.toDouble(), 100.0)
        assertEquals(57.0, m.romCm, 1.5)
        assertTrue(m.peakVelocity.velocityMs < 0.5)
        // The floor reads 0 cm on the height chart.
        val floor = m.series.filter { it.tMs < m.liftOffMs }
        assertTrue(floor.isNotEmpty())
        floor.forEach { assertEquals(0.0, it.heightM * 100, 0.5) }
    }

    @Test
    fun `a rise shorter than 0_4 s is not a rep`() {
        val s = signal(track(listOf(still(1.0, 0.0), cosine(0.3, 0.0, 0.3), still(0.3, 0.3), cosine(0.3, 0.3, 0.0), still(1.0, 0.0))))
        assertTrue(VideoRepDetector.detect(s).reps.isEmpty())
    }

    @Test
    fun `fallback - no zigzag rep, take the rise over 50 percent of the range lasting at least 0_4 s`() {
        // An 8 cm lift: under the 10 cm rep minimum, so the zigzag finds no rep.
        val s = signal(track(listOf(still(1.0, 0.0), cosine(0.8, 0.0, 0.08), still(0.6, 0.08))))
        val detection = VideoRepDetector.detect(s)
        assertEquals(1, detection.reps.size)
        val rep = RepMetricsCalculator.compute(s, detection).single()
        assertEquals(8.0, rep.romCm, 1.0)
        assertEquals(1000.0, rep.liftOffMs.toDouble(), 100.0)
    }

    @Test
    fun `debug CSV has a header and one row per frame`() {
        val samples = track(listOf(still(1.0, 0.0), cosine(1.0, 0.0, 0.5), still(0.5, 0.5)))
        val csv = AnalyzeVideoSetUseCase().frameCsv(samples, 0.001).trim().lines()
        assertEquals("t,xImg,yImg,xRef,yRef,confidence,inliers,homographyAccepted,height_cm,v_mps,lost,model,inlierQuarters,edgeScore,method,xOther,yOther", csv.first())
        assertEquals(samples.size + 1, csv.size)
        val last = csv.last().split(',')
        assertEquals(csv.first().split(',').size, last.size)
        assertEquals(50.0, last[8].toDouble(), 1.0)
    }

    @Test
    fun `22778 - setup plateau 3_5 cm above the video start, lift-off is still the real pull`() {
        // Video starts low, the bar settles 3.5 cm higher for the setup, the 57 cm pull takes 2.07 s
        // from 7 s, 250 kg. The old "< 3 cm above the lowest point" rule never matched here.
        val segments = listOf(
            still(0.8, 0.0), cosine(0.6, 0.0, 0.035), still(5.6, 0.035),
            cosine(2.07, 0.035, 0.605), still(1.0, 0.605),
        )
        val samples = track(segments, noiseMm = 0.4)
        val reps = AnalyzeVideoSetUseCase().execute(samples, metersPerPixel = 0.001, massKg = 250.0)
        assertEquals(1, reps.size)
        val m = reps.single().analysis.metrics!!
        assertEquals(7000.0, m.liftOffMs.toDouble(), 100.0)
        assertEquals(2070.0, (m.concentricEndMs - m.liftOffMs).toDouble(), 200.0)
        assertEquals(57.0, m.romCm, 1.5)
        // Floor = the setup plateau → 0 cm on the chart.
        m.series.filter { it.tMs in (m.liftOffMs - 500)..m.liftOffMs }.forEach { assertEquals(0.0, it.heightM * 100, 0.5) }
        // Mean power ≈ m·g·mean v (the bar starts and ends at rest, so m·a averages out).
        val a = reps.single().analysis
        assertEquals(250.0 * 9.81 * a.meanConcentricVelocityMs, a.meanPowerWatts, 60.0)
    }

    @Test
    fun `threshold crossings are read between the two frames`() {
        val t = doubleArrayOf(0.0, 100.0, 200.0)
        val v = doubleArrayOf(0.0, 0.2, 0.0)
        assertEquals(25.0, RepMetricsCalculator.crossingMs(t, v, 0, 1, 0.05)!!, 1e-9)
        assertEquals(175.0, RepMetricsCalculator.crossingMs(t, v, 1, 2, 0.05)!!, 1e-9)
        assertNull("never passes it", RepMetricsCalculator.crossingMs(t, v, 0, 1, 0.5))
        assertNull("outside the video", RepMetricsCalculator.crossingMs(t, v, 2, 3, 0.05))
    }

    @Test
    fun `fast lift - the light window keeps the peak the normal one flattens`() {
        val s = signal(track(listOf(still(1.0, 0.0), cosine(0.6, 0.0, 0.5), still(1.0, 0.5))))
        val truePeak = 0.5 * PI / (2 * 0.6)
        assertTrue(s.velocityMs.max() < truePeak * 0.96)
        assertEquals(truePeak, s.lightVelocityMs.max(), truePeak * 0.03)
        val rep = RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
        assertEquals(s.lightVelocityMs.max(), rep.peakVelocity.velocityMs, 1e-9)
        assertEquals(rep.peakVelocity.velocityMs, rep.series.maxOf { it.velocityMs }, 1e-9)
    }

    @Test
    fun `slow lift keeps the normal window for its peak`() {
        val s = signal(track(listOf(still(1.0, 0.0), cosine(2.1, 0.0, 0.57), still(1.0, 0.57)), noiseMm = 1.0))
        val rep = RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
        assertEquals(s.velocityMs.max(), rep.peakVelocity.velocityMs, 1e-9)
    }

    @Test
    fun `one SG pass - 9 samples at 30 fps and the peak velocity isn't smoothed away`() {
        assertEquals(9, BarSignalBuilder.sgWindow(1000.0 / 30))
        // 57 cm in 2.07 s, cosine profile: true peak = 0.57·π/(2·2.07) = 0.4325 m/s.
        val s = signal(track(listOf(still(1.0, 0.0), cosine(2.07, 0.0, 0.57), still(1.0, 0.57))))
        val truePeak = 0.57 * PI / (2 * 2.07)
        assertEquals(truePeak, s.velocityMs.max(), truePeak * 0.02)
    }

    @Test
    fun `smoothed height and velocity come from the same fit`() {
        // A parabola is reproduced exactly by a quadratic fit: value and slope both exact.
        val t = (0 until 30).map { it * 33.3 }
        val p = t.map { val ts = it / 1000; 0.2 + 0.5 * ts + 0.3 * ts * ts }
        val (value, velocity) = SavitzkyGolayFilter.smoothWithVelocity(p, t, 9)
        t.indices.forEach { i ->
            val ts = t[i] / 1000
            assertEquals(p[i], value[i], 1e-9)
            assertEquals(0.5 + 0.6 * ts, velocity[i], 1e-9)
        }
    }

    /** Speed of a bench press rep that nearly stops halfway (m/s, every 0.1 s from the chest). */
    private val grind = doubleArrayOf(
        0.00, 0.36, 0.43, 0.34, 0.26, 0.20, 0.13, 0.09, 0.07, 0.06, 0.07, 0.07, 0.06, 0.08, 0.09, 0.11, 0.11, 0.09, 0.12, 0.14, 0.14, 0.05
    )

    /** The grind at [share] of its speed: down, one rep up, held at the top. */
    private fun grindRep(share: Double): RepMetrics {
        val heights = grind.indices.map { i -> (1..i).sumOf { (grind[it - 1] + grind[it]) / 2 * 0.1 } * share }
        fun height(u: Double): Double {
            val at = u * (heights.size - 1)
            val before = at.toInt().coerceAtMost(heights.size - 2)
            return heights[before] + (heights[before + 1] - heights[before]) * (at - before)
        }
        val top = heights.last()
        val s = signal(track(listOf(still(1.0, top), cosine(1.5, top, 0.0), still(0.3, 0.0), Segment(2.1, ::height), still(1.0, top))))
        return RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
    }

    @Test
    fun `a grind goes on to the top`() {
        val rep = grindRep(share = 1.0)
        assertEquals(31.0, rep.romCm, 2.0)
        assertEquals(2.1, (rep.concentricEndMs - rep.liftOffMs) / 1000.0, 0.25)
    }

    @Test
    fun `a slower grind is still one whole rep`() {
        val rep = grindRep(share = 0.6)
        assertEquals(18.5, rep.romCm, 2.0)
        assertEquals(2.1, (rep.concentricEndMs - rep.liftOffMs) / 1000.0, 0.3)
    }

    @Test
    fun `holding a deadlift at the top doesn't make the rep longer`() {
        // Held for 3 s while the bar creeps up another 5 mm.
        val s = signal(track(listOf(still(1.0, 0.0), cosine(1.0, 0.0, 0.5), Segment(3.0, { u -> 0.5 + 0.005 * u }), cosine(0.8, 0.505, 0.0))))
        val rep = RepMetricsCalculator.compute(s, VideoRepDetector.detect(s)).single()
        assertEquals(2000.0, rep.concentricEndMs.toDouble(), 120.0)
    }
}
