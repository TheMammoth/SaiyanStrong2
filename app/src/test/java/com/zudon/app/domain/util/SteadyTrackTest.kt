package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.usecase.AnalyzeVideoSetUseCase
import com.zudon.app.presentation.screens.barpath.barPosition
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/** Three real clips (docs/shaky_correction, the numbers are from its README) and drawn ones, 1 px = 1 mm. */
class SteadyTrackTest {
    private val useCase = AnalyzeVideoSetUseCase()

    /** [scale] = m per px of the video, from its height_cm and yRef. */
    private inner class Clip(file: String, val scale: Double) {
        val raw = trackFromCsv("shaky_correction/$file")
        val clean = useCase.cleanTrack(raw, scale)
        val reps: List<RepMetrics> = useCase.execute(clean, scale, massKg = 100.0).map { it.analysis.metrics!! }

        /** How much the height shakes from one frame to the next between the first and the last rep (mm). */
        val jitterMm: Double by lazy {
            val lift = clean.filter { !it.interpolated && it.timestampMs in reps.first().liftOffMs..reps.last().concentricEndMs }
            val rests = (3 until lift.size - 3).map { i ->
                val near = lift.subList(i - 3, i + 4)
                heightMm(lift[i]) - cubicAt(near.map { (it.timestampMs - lift[i].timestampMs) / 100.0 }, near.map(::heightMm))
            }
            sqrt(rests.sumOf { (it - rests.average()) * (it - rests.average()) } / rests.size)
        }

        private fun heightMm(s: BarPathSample) = -s.referenceYPx * scale * 1000
    }

    private val bench by lazy { Clip("bench_160x6_track.csv", 0.00086669) }
    private val squat by lazy { Clip("squat_220_track.csv", 0.00096261) }
    private val deadlift by lazy { Clip("deadlift_250_after_fix_track.csv", 0.00060197) }

    /** The best cubic through ([x], [y]), at 0. */
    private fun cubicAt(x: List<Double>, y: List<Double>): Double {
        val rows = Array(4) { r -> DoubleArray(5) { c -> if (c < 4) x.sumOf { power(it, r + c) } else x.indices.sumOf { power(x[it], r) * y[it] } } }
        for (i in 0 until 4) {
            val pivot = (i until 4).maxBy { abs(rows[it][i]) }
            rows[i] = rows[pivot].also { rows[pivot] = rows[i] }
            for (r in 0 until 4) if (r != i) {
                val factor = rows[r][i] / rows[i][i]
                for (c in i until 5) rows[r][c] -= factor * rows[i][c]
            }
        }
        return rows[0][4] / rows[0][0]
    }

    private fun power(value: Double, exponent: Int) = (1..exponent).fold(1.0) { product, _ -> product * value }

    @Test
    fun `bench - six whole reps`() {
        assertEquals(6, bench.reps.size)
        assertArrayEquals(doubleArrayOf(23.0, 23.0, 24.0, 26.0, 31.0, 30.0), bench.reps.map { it.romCm }.toDoubleArray(), 1.5)
        assertTrue(bench.reps.all { it.romCm > 20.0 })
        assertArrayEquals(
            doubleArrayOf(0.424, 0.454, 0.543, 0.560, 0.525, 0.406), bench.reps.map { it.peakVelocity.velocityMs }.toDoubleArray(), 0.02
        )
        assertTrue("jitter ${bench.jitterMm} mm", bench.jitterMm < 1.0)
    }

    @Test
    fun `squat - the fastest place comes after the slow one`() {
        val rep = squat.reps.single()
        assertEquals(61.7, rep.romCm, 1.5)
        assertEquals(0.721, rep.peakVelocity.velocityMs, 0.02)
        assertEquals(55.0, rep.peakVelocity.heightCm, 4.0)
        assertEquals(0.187, rep.stickingPoint!!.velocityMs, 0.015)
        assertEquals(24.0, rep.stickingPoint!!.heightCm, 3.0)
        assertEquals(rep.peakVelocity, rep.secondPeak)
        assertEquals("today's average", 0.321, rep.meanConcentricVelocityMs, 0.321 * 0.02)
    }

    @Test
    fun `deadlift - peak, slow place and second peak`() {
        val rep = deadlift.reps.single()
        assertEquals(53.5, rep.romCm, 1.0)
        assertEquals(0.361, rep.peakVelocity.velocityMs, 0.01)
        assertEquals(19.0, rep.peakVelocity.heightCm, 3.0)
        assertEquals(0.287, rep.stickingPoint!!.velocityMs, 0.015)
        assertEquals(29.0, rep.stickingPoint!!.heightCm, 3.0)
        assertEquals(0.343, rep.secondPeak!!.velocityMs, 0.015)
        assertEquals(43.0, rep.secondPeak!!.heightCm, 3.0)
        assertEquals("today's average", 0.225, rep.meanConcentricVelocityMs, 0.225 * 0.02)
    }

    @Test
    fun `the drawn path sits on the plate in every frame`() {
        for (clip in listOf(bench, squat, deadlift)) {
            clip.clean.zip(clip.raw).filter { !it.first.interpolated }.forEach { (now, raw) ->
                val offCm = hypot(now.pictureXPx - raw.xPx, now.pictureYPx - raw.yPx) * clip.scale * 100
                assertTrue("$offCm cm at ${raw.timestampMs}", offCm <= 1.2)
            }
        }
    }

    @Test
    fun `the raw places stay, and doing it again changes nothing`() {
        clipsAndRaw().forEach { (clean, raw) ->
            clean.zip(raw).filter { !it.first.interpolated }.forEach { (now, before) ->
                assertEquals(before, now.copy(steadyXPx = null, steadyYPx = null, steadyStableXPx = null, steadyStableYPx = null))
            }
        }
        assertEquals(squat.clean, useCase.cleanTrack(squat.clean, squat.scale))
    }

    private fun clipsAndRaw() = listOf(bench, squat, deadlift).map { it.clean to it.raw }

    // Drawn clips.

    /** Goes by the edge, with a template beside it. [phone] = how far the picture has moved down (px), [height] in m. */
    private fun drawn(
        fps: Int, seconds: Double, noisePx: Double = 0.3, phone: (Double) -> Double = { 0.0 },
        template: (Double) -> Double? = { 30.0 }, number: (Double) -> Int? = { null }, height: (Double) -> Double,
    ): List<BarPathSample> {
        val random = Random(3)
        fun noise() = random.nextGaussian() * noisePx
        return (0..(seconds * fps).toInt()).map { i ->
            val t = i / fps.toDouble()
            val y = 900 - height(t) * 1000 + phone(t)
            val seen = y + noise()
            val measuredPhone = phone(t) + noise()
            BarPathSample(
                timestampMs = (t * 1000).toLong(), xPx = 500.0, yPx = seen, stableXPx = 500.0, stableYPx = seen - measuredPhone,
                homography = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, -measuredPhone, 0.0, 0.0, 1.0), homographyAccepted = true,
                confidence = 0.9, edgeScore = 0.9, byEdge = true,
                otherXPx = template(t)?.let { 503.0 }, otherYPx = template(t)?.let { y + it + noise() / 10 }, templateNumber = number(t),
            )
        }
    }

    private fun signalOf(samples: List<BarPathSample>) = BarSignalBuilder.build(useCase.cleanTrack(samples, 0.001), 0.001)!!

    /** Up 50 cm between 1.5 and 3 s: at most 0.52 m/s. */
    private fun pull(t: Double) = 0.25 * (1 - cos(PI * ((t - 1.5) / 1.5).coerceIn(0.0, 1.0)))

    private val rates = listOf(30, 60, 120)

    @Test
    fun `a jolt of the phone never becomes bar speed`() {
        for (fps in rates) {
            val signal = signalOf(drawn(fps, 5.0, phone = { 30 * ((it - 2.5) / 0.1).coerceIn(0.0, 1.0) }) { 0.0 })
            assertTrue("curve at $fps", signal.curveVelocityMs.all { abs(it) < 0.05 })
            assertTrue("normal at $fps", signal.velocityMs.all { abs(it) < 0.05 })
        }
    }

    @Test
    fun `a slow walk of the phone is taken out`() {
        for (fps in rates) {
            val signal = signalOf(drawn(fps, 5.0, phone = { 60 * (1 - cos(PI * it / 5)) }) { 0.0 })
            assertTrue("speed at $fps", signal.curveVelocityMs.all { abs(it) < 0.05 })
            assertTrue("height at $fps", signal.heightM.all { abs(it) < 0.005 })
        }
    }

    @Test
    fun `a new tap in the middle of the lift is no step`() {
        // Told by the track, or only seen in one from before.
        for (told in listOf(true, false)) {
            val samples = drawn(30, 5.0, template = { if (it < 2.2) 30.0 else -12.0 }, number = { if (!told) null else if (it < 2.2) 0 else 1 }, height = ::pull)
            assertCloseToPull(samples, "told $told")
        }
    }

    @Test
    fun `a template that is lost for a while is no step`() {
        assertCloseToPull(drawn(30, 5.0, template = { if (it in 1.9..2.6) null else 30.0 }, height = ::pull), "in the middle")
        assertCloseToPull(drawn(30, 5.0, template = { if (it < 2.2) 30.0 else null }, height = ::pull), "to the end")
    }

    private fun assertCloseToPull(samples: List<BarPathSample>, name: String) {
        val signal = signalOf(samples)
        val start = signal.heightM.first()
        signal.tMs.forEachIndexed { i, t ->
            assertEquals("$name, height at $t", pull(t / 1000), signal.heightM[i] - start, 0.008)
            val speed = (pull(t / 1000 + 0.01) - pull(t / 1000 - 0.01)) / 0.02
            assertEquals("$name, speed at $t", speed, signal.curveVelocityMs[i], 0.05)
        }
    }

    @Test
    fun `nothing bends away at the ends of the clip`() {
        // The phone moves evenly from the first frame to the last, and one frame at each end is wrong.
        val samples = drawn(30, 3.0, noisePx = 0.0, phone = { 100 * it }) { 0.0 }.mapIndexed { i, s ->
            if (i == 1 || i == 89) s.copy(stableYPx = s.stableYPx!! + 15) else s
        }
        SteadyTrack.of(samples, 0.001).forEach { assertEquals("at ${it.timestampMs}", 900.0, it.referenceYPx, 1.0) }
    }

    @Test
    fun `a rejected frame doesn't count`() {
        val samples = drawn(30, 3.0, noisePx = 0.0) { 0.0 }.mapIndexed { i, s ->
            if (i in 40..50) s.copy(stableYPx = s.stableYPx!! + 40, homographyAccepted = false) else s
        }
        SteadyTrack.of(samples, 0.001).forEach { assertEquals(900.0, it.referenceYPx, 0.01) }
    }

    @Test
    fun `a clip that goes by the template keeps its places`() {
        val samples = drawn(30, 3.0, height = ::pull).map { it.copy(byEdge = false) }
        SteadyTrack.of(samples, 0.001).zip(samples).forEach { (now, raw) ->
            assertEquals(raw.xPx, now.pictureXPx, 0.0)
            assertEquals(raw.yPx, now.pictureYPx, 0.0)
        }
    }

    @Test
    fun `without a camera correction only the edge is made steady`() {
        val samples = drawn(30, 3.0, height = ::pull).map { it.copy(stableXPx = null, stableYPx = null, homography = null) }
        SteadyTrack.of(samples, 0.001).forEach {
            assertNull(it.steadyStableYPx)
            assertEquals(it.pictureYPx, it.referenceYPx, 0.0)
        }
    }

    @Test
    fun `the dot is on the bar although the homography of its frame is wrong`() {
        val samples = drawn(30, 5.0, height = ::pull).mapIndexed { i, s ->
            if (i == 70) s.copy(homography = doubleArrayOf(1.0, 0.0, 20.0, 0.0, 1.0, -25.0, 0.0, 0.0, 1.0), stableXPx = 520.0, stableYPx = s.yPx - 25) else s
        }
        val clean = useCase.cleanTrack(samples, 0.001)
        for (s in clean) {
            val (x, y) = barPosition(clean, s.timestampMs)!!
            assertEquals(s.pictureXPx, x, 1e-6)
            assertEquals(s.pictureYPx, y, 1e-6)
        }
        assertEquals(500.0, clean[70].referenceXPx, 1.0)
    }
}
