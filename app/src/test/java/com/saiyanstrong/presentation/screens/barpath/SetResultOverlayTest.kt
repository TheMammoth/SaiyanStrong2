package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.util.barpath.toSourcePx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetResultOverlayTest {

    /** Camera shifted by (dx, dy) relative to the reference frame: current → reference = translate(-dx, -dy). */
    private fun shift(dx: Double, dy: Double) = doubleArrayOf(1.0, 0.0, -dx, 0.0, 1.0, -dy, 0.0, 0.0, 1.0)

    private fun rep(liftOff: Long, concEnd: Long, eccStart: Long? = null, eccDuration: Long? = null, series: List<SeriesPoint> = emptyList()) =
        RepMetrics(
            liftOffMs = liftOff, concentricEndMs = concEnd, romCm = 50.0, fullLockoutCm = 50.0,
            meanConcentricVelocityMs = 0.5, peakVelocity = VelocityAtHeight(0.8, 20.0, liftOff + 100),
            stickingPoint = null, secondPeak = null, driftMinCm = 0.0, driftMaxCm = 0.0,
            eccentricDurationMs = eccDuration, peakEccentricVelocityMs = eccDuration?.let { 0.9 },
            series = series, eccentricStartMs = eccStart,
        )

    @Test
    fun `inverse homography undoes the homography`() {
        val h = doubleArrayOf(1.02, 0.03, 12.0, -0.01, 0.98, -7.0, 1e-5, -2e-5, 1.0)
        val inv = invertHomography(h)!!
        val (x, y) = applyHomography(h, 300.0, 400.0)
        val (bx, by) = applyHomography(inv, x, y)
        assertEquals(300.0, bx, 1e-6)
        assertEquals(400.0, by, 1e-6)
        assertNull(invertHomography(DoubleArray(9)))
    }

    @Test
    fun `path is drawn in the current frame - a reference point lands where the plate is now`() {
        // Plate rises 0 → -40 px in the reference frame; the phone pans +30 px right during the clip.
        val samples = (0..4).map { i ->
            val pan = 7.5 * i
            val refY = 500.0 - 10.0 * i
            BarPathSample(
                timestampMs = 1000L + 100 * i, xPx = 200.0 + pan, yPx = refY,
                stableXPx = 200.0, stableYPx = refY, homography = shift(pan, 0.0)
            )
        }
        val segments = overlaySegments(samples, listOf(rep(1000, 1400)), currentMs = 1400)
        assertEquals(4, segments.size)
        assertTrue(segments.all { it.phase == PathPhase.CONCENTRIC })
        // Every point is shifted by the CURRENT frame's pan (30 px), so the line ends on the plate.
        assertEquals(230.0, segments.last().x1, 1e-9)
        assertEquals(460.0, segments.last().y1, 1e-9)
        assertEquals(230.0, segments.first().x0, 1e-9)
    }

    @Test
    fun `only the path up to playback time is drawn, split into concentric and eccentric`() {
        val samples = (0..9).map { i -> BarPathSample(timestampMs = 100L * i, xPx = 0.0, yPx = i.toDouble()) }
        val reps = listOf(rep(liftOff = 0, concEnd = 400, eccStart = 500, eccDuration = 400))
        val upTo300 = overlaySegments(samples, reps, currentMs = 300)
        assertEquals(3, upTo300.size)
        val all = overlaySegments(samples, reps, currentMs = 900)
        assertEquals(4, all.count { it.phase == PathPhase.CONCENTRIC })
        assertEquals(4, all.count { it.phase == PathPhase.ECCENTRIC })
        // 400 → 500 ms is between the phases (lockout): not drawn.
        assertEquals(8, all.size)
    }

    @Test
    fun `no camera data falls back to raw positions`() {
        val samples = listOf(
            BarPathSample(timestampMs = 0, xPx = 10.0, yPx = 20.0, stableXPx = 99.0, stableYPx = 99.0),
            BarPathSample(timestampMs = 100, xPx = 11.0, yPx = 21.0, stableXPx = 99.0, stableYPx = 99.0),
        )
        val seg = overlaySegments(samples, listOf(rep(0, 100)), 100).single()
        assertEquals(10.0, seg.x0, 0.0)
        assertEquals(21.0, seg.y1, 0.0)
    }

    @Test
    fun `readout shows live speed and height, and the finished rep after its concentric`() {
        val series = listOf(SeriesPoint(900, 0.0, 0.0, 0.0), SeriesPoint(1200, 0.25, 0.6, 0.0), SeriesPoint(1500, 0.5, 0.0, 0.0))
        val r = rep(1000, 1500, series = series)
        val during = readoutAt(1210, listOf(r))
        assertEquals(0.6, during.speedMs!!, 0.0)
        assertEquals(25.0, during.heightCm!!, 1e-9)
        assertNull(during.finished)
        assertEquals(r, readoutAt(1500, listOf(r)).finished)
        val outside = readoutAt(5000, listOf(r))
        assertNull(outside.speedMs)
        assertEquals(r, outside.finished)
    }

    @Test
    fun `numbers are never from two reps - the old ones go when the next lowering ends`() {
        // Bench: each lowering comes before its lift.
        val first = rep(2000, 3000, eccStart = 1000, eccDuration = 900)
        val second = rep(5000, 6000, eccStart = 4000, eccDuration = 900)
        val reps = listOf(first, second)
        assertNull(readoutAt(1800, reps).lowered)
        assertEquals(first, readoutAt(1900, reps).lowered)
        assertNull(readoutAt(1900, reps).finished)
        assertEquals(first, readoutAt(4500, reps).lowered)
        assertEquals(first, readoutAt(4500, reps).finished)
        assertEquals(second, readoutAt(4900, reps).lowered)
        assertNull(readoutAt(4900, reps).finished)
        assertEquals(second, readoutAt(6000, reps).finished)
    }

    @Test
    fun `deadlift - the lowering time comes after the lift's numbers and stays during the next lift`() {
        val first = rep(1000, 2000, eccStart = 2500, eccDuration = 800)
        val reps = listOf(first, rep(3500, 4500, eccStart = 5000, eccDuration = 800))
        assertEquals(first, readoutAt(2600, reps).finished)
        assertNull(readoutAt(2600, reps).lowered)
        assertEquals(first, readoutAt(4000, reps).finished)
        assertEquals(first, readoutAt(4000, reps).lowered)
        assertEquals("Lowering", numberLines(readoutAt(4000, reps), ConfidenceLevel.GREEN).last().first)
        assertEquals(listOf("Path only" to ""), numberLines(readoutAt(4000, reps), ConfidenceLevel.RED))
    }

    @Test
    fun `the dot is on the bar outside the reps too, and waits while the plate is lost`() {
        val samples = (0..5).map { i ->
            BarPathSample(
                timestampMs = 100L * i, xPx = 200.0 + 10 * i, yPx = 500.0,
                stableXPx = 200.0, stableYPx = 500.0, homography = shift(10.0 * i, 0.0), interpolated = i == 3
            )
        }
        assertEquals(210.0, barPosition(samples, 100)!!.first, 1e-9)
        // Lost at 300 ms: the last measured point, moved along with the camera.
        assertEquals(230.0, barPosition(samples, 300)!!.first, 1e-9)
        assertEquals(250.0, barPosition(samples, 500)!!.first, 1e-9)
        assertNull("outside the frame", barPosition(samples, 500, frameWidth = 240, frameHeight = 800))
        assertNull("before the first point", barPosition(samples, -50))
    }

    @Test
    fun `working-frame homography re-expressed in source px maps source points the same way`() {
        val scale = 0.5 // working frame = half the source size
        val hWork = doubleArrayOf(1.01, 0.02, 6.0, -0.02, 0.99, -3.0, 2e-5, 1e-5, 1.0)
        val hSrc = toSourcePx(hWork, scale)
        val (wx, wy) = applyHomography(hWork, 640.0 * scale, 900.0 * scale)
        val (sx, sy) = applyHomography(hSrc, 640.0, 900.0)
        assertEquals(wx / scale, sx, 1e-9)
        assertEquals(wy / scale, sy, 1e-9)
    }

    @Test
    fun `progress label and chart axis`() {
        assertEquals("120 / 450 frames", framesLabel(120, 450))
        assertEquals("120 frames", framesLabel(120, 0))
        val series = listOf(SeriesPoint(500, 0.0, 0.0, 0.0), SeriesPoint(2500, 0.5, 0.1, 0.0))
        assertEquals(500L..2500L, chartTimeRange(listOf(rep(600, 2000, series = series))))
        assertNull(chartTimeRange(emptyList()))
        val range = chartValueRange(listOf(-0.4, 0.8))
        assertTrue(range.start < -0.4 && range.endInclusive > 0.8)
        assertTrue(chartValueRange(listOf(10.0, 50.0)).start < 0.0) // baseline 0 always on the chart
    }

    @Test
    fun `rep card gains peak height and sticking point when detail metrics exist`() {
        val base = RepCardData(emptyList(), "Deadlift", 140.0, 0.5, 0.8, 0.5, 1.0, 0L)
        assertEquals(4, repCardCells(base).size)
        val withSticking = rep(0, 1000).copy(stickingPoint = VelocityAtHeight(0.3, 34.0, 500))
        val cells = repCardCells(base.copy(metrics = withSticking))
        assertEquals(6, cells.size)
        assertEquals(Triple("PEAK AT HEIGHT", "20", "cm"), cells[4])
        assertEquals("34", cells[5].second)
    }

    @Test
    fun `average power comes with the finished rep, and never on path only`() {
        val rep = rep(1000, 2000)
        val done = readoutAt(2500, listOf(rep))
        assertTrue("Average power" to "0.90 hp" in numberLines(done, ConfidenceLevel.GREEN, 662.0))
        assertTrue(numberLines(done, ConfidenceLevel.GREEN, null).none { it.first == "Average power" })
        assertTrue(numberLines(readoutAt(1500, listOf(rep)), ConfidenceLevel.GREEN, 662.0).none { it.first == "Average power" })
        assertEquals(listOf("Path only" to ""), numberLines(done, ConfidenceLevel.RED, 662.0))
    }

    @Test
    fun `numbers box gets smaller only when it covers too much`() {
        assertEquals(1f, numbersBoxScale(width = 177f, height = 156f, pictureWidth = 374f, maxHeight = 600f), 0f)
        // Text at 150% on a small phone: 60% of the picture's width, no more.
        val narrow = numbersBoxScale(width = 245f, height = 216f, pictureWidth = 248f, maxHeight = 400f)
        assertEquals(0.6f * 248f, 245f * narrow, 0.01f)
        // A video on its side: the last line stays in the picture.
        val low = numbersBoxScale(width = 245f, height = 216f, pictureWidth = 338f, maxHeight = 130f)
        assertEquals(130f, 216f * low, 0.01f)
    }

    @Test
    fun `rep card shows horsepower under the confidence rule`() {
        val card = RepCardData(emptyList(), "Deadlift", 250.0, 0.27, 0.39, 0.58, 2.0, 0L, meanPowerWatts = 662.0)
        assertEquals("0.90 hp" to "662 W average power", repCardPower(card))
        assertEquals("0.90 hp est.", repCardPower(card.copy(confidenceLevel = ConfidenceLevel.AMBER))?.first)
        assertNull(repCardPower(card.copy(confidenceLevel = ConfidenceLevel.RED)))
        assertNull(repCardPower(card.copy(meanPowerWatts = null)))
    }

    @Test
    fun `marker is drawn on its own series sample`() {
        val series = listOf(SeriesPoint(0, 0.0, 0.0, 0.0), SeriesPoint(33, 0.1, 0.30, 0.0), SeriesPoint(67, 0.2, 0.39, 0.0))
        assertEquals(series[2], markerSample(VelocityAtHeight(0.39, 20.0, 67), series))
        assertEquals(series[1], markerSample(VelocityAtHeight(0.3, 10.0, 40), series))
        assertNull(markerSample(VelocityAtHeight(0.3, 10.0, -1), series))
    }

    @Test
    fun `tiny speeds show as 0_00, never -0_00`() {
        assertEquals("0.00", formatSpeed(-0.004))
        assertEquals("0.00", formatSpeed(0.0049))
        assertEquals("-0.01", formatSpeed(-0.0051))
        assertEquals("0.39", formatSpeed(0.39))
    }

    @Test
    fun `heights show as 0, never -0`() {
        assertEquals("0", formatHeightCm(-0.4))
        assertEquals("0", formatHeightCm(0.4))
        assertEquals("-1", formatHeightCm(-0.6))
        assertEquals("32", formatHeightCm(31.6))
    }

    @Test
    fun `the chart never draws two reps at the same moment, and never cuts off a lift`() {
        fun series(times: LongProgression) = times.map { SeriesPoint(it, 0.0, 0.0, 0.0) }
        val first = rep(600, 1500, series = series(100L..1900L step 100))
        // Starts half a second before its own movement, that's still during the first lift.
        val second = rep(1800, 3000, series = series(1300L..3300L step 100))
        val drawn = chartSeries(listOf(first, second)).map { points -> points.first().tMs to points.last().tMs }
        assertEquals(listOf(100L to 1400L, 1500L to 3300L), drawn)
        assertEquals(listOf(first.series), chartSeries(listOf(first)))
    }

    @Test
    fun `overlay breaks at lost points and never leaves the frame`() {
        val rep = RepMetrics(
            liftOffMs = 0, concentricEndMs = 1000, romCm = 50.0, fullLockoutCm = 50.0, meanConcentricVelocityMs = 0.3,
            peakVelocity = VelocityAtHeight(0.4, 20.0, 500), stickingPoint = null, secondPeak = null,
            driftMinCm = 0.0, driftMaxCm = 0.0, eccentricDurationMs = null, peakEccentricVelocityMs = null,
            series = emptyList(), eccentricStartMs = null,
        )
        val samples = (0..6).map { i -> BarPathSample(i * 100L, 100.0, 500.0 - i * 10) }.toMutableList()
        samples[3] = samples[3].copy(interpolated = true)
        samples[5] = samples[5].copy(yPx = -40.0)  // off the top of the frame
        val segments = overlaySegments(samples, listOf(rep), currentMs = 1000, frameWidth = 400, frameHeight = 800)
        // 0–1, 1–2 drawn; 2–3, 3–4 broken (LOST); 4–5, 5–6 broken (off-frame).
        assertEquals(2, segments.size)
        segments.forEach { seg -> assertTrue(seg.y0 in 0.0..800.0 && seg.y1 in 0.0..800.0) }
    }

    @Test
    fun `numbers box goes on the side away from the path`() {
        val reps = listOf(rep(1000, 2000))
        fun at(x: Double, tMs: Long = 1500) = BarPathSample(timestampMs = tMs, xPx = x, yPx = 0.0)
        assertEquals(true, readoutOnLeft(listOf(at(700.0)), reps, 1000))
        assertEquals(false, readoutOnLeft(listOf(at(300.0)), reps, 1000))
        // Outside the rep nothing is drawn, so it doesn't count.
        assertEquals(false, readoutOnLeft(listOf(at(300.0), at(990.0, 5000), at(990.0, 5100)), reps, 1000))
        assertEquals(true, readoutOnLeft(emptyList(), reps, 1000))
    }

    @Test
    fun `reps are marked inside the trimmed part`() {
        val marks = repMarks(listOf(rep(500, 900), rep(2000, 3000), rep(4500, 6000)), 1000L..5000L)
        assertEquals(listOf(0.25f..0.5f, 0.875f..1f), marks)
        assertTrue(repMarks(listOf(rep(0, 100)), 0L..0L).isEmpty())
    }
}
