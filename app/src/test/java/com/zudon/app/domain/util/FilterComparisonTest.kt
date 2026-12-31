package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Known lifts through today's filter and the Butterworth ones. 1 px = 1 mm, up is less y. */
class FilterComparisonTest {

    private val scale = 0.001

    /** Still for 1.5 s, up 50 cm in 1 s, still again: peak 0.785 m/s at 2.0 s. */
    private fun pull(t: Double): Double = when {
        t < 1.5 -> 0.0
        t < 2.5 -> 0.25 * (1 - cos(PI * (t - 1.5)))
        else -> 0.5
    }

    /** 3 s long, nearly stops at 1.3 s. */
    private val stickingHeights: DoubleArray = DoubleArray(3001).also { heights ->
        fun speed(t: Double) = 0.36 * sin(PI * t / 3.0).coerceAtLeast(0.0) * (1 - 0.6 * exp(-((t - 1.3) / 0.3).let { it * it }))
        for (i in 1..3000) heights[i] = heights[i - 1] + (speed((i - 1) / 1000.0) + speed(i / 1000.0)) / 2000.0
    }
    private fun slowPull(t: Double) = stickingHeights[((t - 1.5) * 1000).toInt().coerceIn(0, 3000)]

    private fun track(
        fps: Double, seconds: Double = 4.0, noiseMm: Double = 0.0, lost: (Double) -> Boolean = { false },
        time: (Int) -> Double = { it / fps }, height: (Double) -> Double = ::pull,
    ): List<BarPathSample> {
        val random = Random(11)
        return generateSequence(0) { it + 1 }.map(time).takeWhile { it <= seconds }.map { t ->
            val y = 900 - height(t) * 1000 + random.nextGaussian() * noiseMm
            val us = Math.round(t * 1_000_000)
            BarPathSample(us / 1000, 300.0, y, interpolated = lost(t), timestampUs = us)
        }.toList()
    }

    private fun table(samples: List<BarPathSample>) = FilterComparison.of(samples, scale)!!

    @Test
    fun `a known pull at 30 and 60 fps`() {
        for (fps in listOf(30.0, 60.0)) {
            val table = table(track(fps))
            val rep = table.reps.single()
            assertEquals(listOf("old SG", "BW 4.0 Hz", "BW 5.0 Hz", "BW 6.0 Hz"), rep.rows.take(4).map { it.name })
            assertEquals(5, rep.rows.size)
            assertEquals(fps, table.framesPerSecond, 0.01)
            assertEquals(0, table.gapCount)
            assertEquals(0.0, table.longestGapMs, 0.0)
            rep.rows.forEach { row ->
                assertEquals("${row.name} at $fps", 0.25 * PI, row.peakMs!!, 0.02)
                assertEquals("${row.name} at $fps", 50.0, row.romCm!!, 0.7)
                assertEquals("mean = way through the same time", row.romCm!! / 100 / ((rep.endMs - rep.startMs) / 1000), row.meanMs!!, 0.001)
                assertEquals(1500.0, row.ownStartMs!!, 80.0)
                assertEquals(2500.0, row.ownEndMs!!, 80.0)
            }
        }
    }

    @Test
    fun `with noise the numbers stay close and the noise is measured`() {
        for (fps in listOf(30.0, 60.0)) {
            val table = table(track(fps, noiseMm = 1.0))
            assertEquals(1.0, table.noiseMm!!, 0.4)
            table.reps.single().rows.take(4).forEach { row ->
                assertEquals("${row.name} at $fps", 0.25 * PI, row.peakMs!!, 0.07)
                assertEquals("${row.name} at $fps", 50.0, row.romCm!!, 1.0)
            }
        }
    }

    @Test
    fun `the first row has the reps of the app and the peak of the old filter`() {
        val samples = track(30.0, noiseMm = 1.0)
        val signal = BarSignalBuilder.build(samples, scale)!!
        val shown = RepMetricsCalculator.compute(signal, VideoRepDetector.detect(signal)).single()
        val rep = table(samples).reps.single()
        assertEquals(shown.meanConcentricVelocityMs, rep.rows.first().meanMs!!, 0.0)
        // A fast lift: the old light window, close to the new curve.
        assertEquals(shown.peakVelocity.velocityMs, rep.rows.first().peakMs!!, 0.06)
        assertEquals(shown.peakVelocity.velocityMs, rep.rows.single { it.name == "BW 5.0 Hz" }.peakMs!!, 0.01)
        assertEquals(shown.romCm, rep.rows.first().romCm!!, 0.0)
        assertEquals(shown.liftOffMs, rep.startMs.toLong())
        assertEquals(shown.concentricEndMs, rep.endMs.toLong())
    }

    @Test
    fun `a slow lift with a sticking point is one rep for every filter`() {
        for (fps in listOf(30.0, 60.0)) {
            val samples = track(fps, seconds = 6.0, noiseMm = 0.5, height = ::slowPull)
            val rep = table(samples).reps.single()
            rep.rows.forEach { assertEquals(it.name, stickingHeights.last() * 100, it.romCm!!, 1.5) }
            val signal = TrackParts.of(samples, scale)!!.filter(5.0)!!.signal
            val metrics = RepMetricsCalculator.compute(signal, VideoRepDetector.detect(signal)).single()
            assertEquals(2800.0, metrics.stickingPoint!!.tMs.toDouble(), 250.0)
        }
    }

    @Test
    fun `uneven frame times`() {
        // 30 fps, every second frame 9 ms late.
        val samples = track(30.0, time = { it / 30.0 + if (it % 2 == 1) 0.009 else 0.0 })
        table(samples).reps.single().rows.forEach {
            assertEquals(it.name, 0.25 * PI, it.peakMs!!, 0.03)
            assertEquals(it.name, 50.0, it.romCm!!, 0.8)
        }
    }

    @Test
    fun `a gap in the middle keeps the rep, and the peak comes only from measured parts`() {
        val table = table(track(60.0, lost = { it > 1.85 && it < 2.15 }))
        val rep = table.reps.single()
        assertTrue(rep.hasGap)
        assertFalse(rep.isStartHidden)
        assertFalse(rep.isEndHidden)
        assertEquals(1, table.gapCount)
        assertEquals(310.0, table.longestGapMs, 30.0)
        rep.rows.drop(1).forEach {
            assertEquals(it.name, 50.0, it.romCm!!, 0.7)
            // The fastest moment is in the gap: at its edges the bar does 0.70 m/s.
            assertEquals(it.name, 0.25 * PI * sin(PI * 0.35), it.peakMs!!, 0.06)
        }
        val filtered = TrackParts.of(track(60.0, lost = { it > 1.85 && it < 2.15 }), scale)!!.filter(6.0)!!
        filtered.signal.tMs.forEachIndexed { i, t -> if (t > 1860 && t < 2140) assertFalse(filtered.isMeasured[i]) }
    }

    @Test
    fun `a gap over the start or the end is told`() {
        val start = table(track(60.0, lost = { it > 1.4 && it < 1.7 })).reps.single()
        assertTrue(start.isStartHidden)
        assertFalse(start.isEndHidden)
        val end = table(track(60.0, lost = { it > 2.3 && it < 2.6 })).reps.single()
        assertFalse(end.isStartHidden)
        assertTrue(end.isEndHidden)
    }

    @Test
    fun `a short gap is no gap`() {
        val table = table(track(60.0, lost = { it > 1.95 && it < 2.05 }))
        assertEquals(0, table.gapCount)
        assertTrue(table.longestGapMs > 90)
        assertFalse(table.reps.single().hasGap)
    }

    @Test
    fun `a very short part between two gaps gives its place but no speed`() {
        val samples = track(60.0, lost = { (it > 1.6 && it < 1.95) || (it > 2.05 && it < 2.4) })
        val filtered = TrackParts.of(samples, scale)!!.filter(6.0)!!
        val middle = filtered.signal.tMs.indexOfFirst { it >= 2000.0 }
        assertFalse(filtered.isMeasured[middle])
        assertEquals(0.25, filtered.signal.heightM[middle], 0.02)
        assertEquals(1, table(samples).reps.size)
    }

    @Test
    fun `a part that begins in the middle of the lift has no false speed at its edge`() {
        val filtered = TrackParts.of(track(60.0, lost = { it > 1.85 && it < 2.15 }), scale)!!.filter(6.0)!!
        filtered.signal.tMs.forEachIndexed { i, t ->
            val seconds = t / 1000 - 1.5
            val real = if (seconds in 0.0..1.0) 0.25 * PI * sin(PI * seconds) else 0.0
            if (filtered.isMeasured[i]) assertEquals("at $t ms", real, filtered.signal.velocityMs[i], 0.06)
        }
    }

    @Test
    fun `no still part - the noise isn't measured`() {
        val samples = track(60.0, seconds = 3.0, height = { 0.25 * (1 - cos(PI * it)) })
        assertNull(FilterComparison.of(samples, scale)!!.noiseMm)
    }

    @Test
    fun `the automatic cutoff is one of the steps, and none for a short clip`() {
        val cutoff = TrackParts.of(track(60.0, noiseMm = 1.0), scale)!!.automaticCutoffHz()
        assertNotNull(cutoff)
        assertTrue(cutoff!! in 4.0..10.0)
        assertEquals(0.0, abs(cutoff * 2 % 1.0), 1e-9)
        assertNull(TrackParts.of(track(30.0, seconds = 0.5, noiseMm = 1.0), scale)!!.automaticCutoffHz())
    }

    @Test
    fun `Durbin-Watson is about 2 for noise and near 0 for a slow wave`() {
        val random = Random(5)
        assertEquals(2.0, TrackParts.durbinWatson(listOf(DoubleArray(4000) { random.nextGaussian() }))!!, 0.15)
        assertTrue(TrackParts.durbinWatson(listOf(DoubleArray(400) { sin(it / 20.0) }))!! < 0.1)
        assertNull(TrackParts.durbinWatson(listOf(DoubleArray(50))))
    }
}
