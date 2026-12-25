package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.TrackedFrame
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.VelocityAtHeight
import com.saiyanstrong.domain.model.VelocityZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultDetailsTest {

    private fun metrics(sticking: VelocityAtHeight? = VelocityAtHeight(0.29, 34.0, 700), second: VelocityAtHeight? = VelocityAtHeight(0.54, 47.0, 1100)) =
        RepMetrics(
            liftOffMs = 0, concentricEndMs = 1420, romCm = 58.0, fullLockoutCm = 58.0, meanConcentricVelocityMs = 0.41,
            peakVelocity = VelocityAtHeight(0.58, 21.0, 300), stickingPoint = sticking, secondPeak = second, driftMinCm = -1.8, driftMaxCm = 2.4,
            eccentricDurationMs = null, peakEccentricVelocityMs = null, series = emptyList()
        )

    private fun rep(index: Int, mean: Double) =
        RepResult(index, BarPathAnalysis(0.58, mean, 900.0, 662.0, 58.0, 2.4, VelocityZone.ABSOLUTE_STRENGTH, metrics()), emptyList())

    private fun assertLines(expected: List<Double>, values: List<Double>) {
        val lines = chartLines(values)
        assertEquals(expected.size, lines.size)
        expected.zip(lines).forEach { (e, line) -> assertEquals(e, line, 1e-9) }
    }

    @Test
    fun `letters at the end of two lines never cover each other`() {
        assertEquals(10f to 40f, keptApart(10f, 40f, 16f))
        assertEquals(12f to 28f, keptApart(18f, 22f, 16f))
        assertEquals(28f to 12f, keptApart(22f, 18f, 16f))
    }

    @Test
    fun `replay of a saved clip counts from the start of the original video`() {
        val frames = (0..4).map { TrackedFrame(timestampMs = 10_000L + it * 100, xPx = 0.0, yPx = 0.0, velocityMps = 0.1) }
        // The clip was cut at 8 s: 2.25 s into the file is 10.25 s in the original.
        assertEquals(2, replayFrameIndex(frames, playerMs = 2_250, timeOffsetMs = 8_000))
        assertEquals(2, replayFrameIndex(frames, playerMs = 10_250, timeOffsetMs = 0))
        assertEquals(0, replayFrameIndex(frames, playerMs = 0, timeOffsetMs = 8_000))
    }

    @Test
    fun `three round lines around the values`() {
        assertLines(listOf(0.0, 30.0, 60.0), listOf(0.0, 58.0))
        assertLines(listOf(0.0, 30.0, 60.0), listOf(-0.4, 60.0)) // the bar at rest
        assertLines(listOf(-0.6, 0.0, 0.6), listOf(-0.53, 0.58))
        assertLines(listOf(0.0, 0.2, 0.4), listOf(0.0, 0.37))
        assertLines(listOf(0.0, 0.5, 1.0), emptyList())
    }

    @Test
    fun `always three lines with everything between them`() {
        for (top in 1..150) for (bottom in listOf(0.0, 0.2, 0.9, 1.7)) {
            val values = listOf(top / 50.0, -bottom * top / 50.0)
            val lines = chartLines(values)
            assertEquals("$values", 3, lines.size)
            assertTrue("$values", lines.first() <= values[1] + 1e-6 && lines.last() >= values[0] - 1e-6 && 0.0 in lines.map { it + 0.0 })
        }
    }

    @Test
    fun `the words under the charts have the numbers`() {
        assertEquals(
            listOf(
                ChartShape.FASTEST to "Fastest: about 0.58 m/s, 21 cm up",
                ChartShape.SLOWED_DOWN to "It slowed down here: 0.29 m/s, 34 cm up (sticking point)",
                ChartShape.FAST_AGAIN to "Fast again: 0.54 m/s, 47 cm up (second peak)"
            ),
            chartWords(metrics())
        )
        val without = chartWords(metrics(sticking = null, second = null))
        assertEquals(2, without.size)
        assertNull(without.last().first)
        assertEquals(listOf(ChartShape.FASTEST), chartWordsForAll(listOf(metrics(sticking = null, second = null))).map { it.first })
    }

    @Test
    fun `details are about the tapped rep, or the best one`() {
        val reps = listOf(rep(1, 0.37), rep(2, 0.41), rep(3, 0.34))
        assertEquals(2, shownRep(reps, null)?.index)
        assertEquals(3, shownRep(reps, 3)?.index)
        assertEquals(2, shownRep(reps, 9)?.index)
        assertNull(shownRep(emptyList(), 1))
        assertEquals("Rep 2, your best rep", repTitle(2, 2))
        assertEquals("Rep 3", repTitle(3, 2))
    }

    @Test
    fun `drift follows the way the lifter faces`() {
        assertEquals(1.8 to 2.4, driftCm(metrics(), lifterFacesRight = true))
        assertEquals(2.4 to 1.8, driftCm(metrics(), lifterFacesRight = false))
    }

    @Test
    fun `the list says when there is nothing`() {
        val analysis = rep(1, 0.4).analysis.copy(metrics = metrics(sticking = null, second = null))
        val values = repDetails(analysis, lifterFacesRight = true).associate { it.label to it.value }
        assertEquals("none", values["Sticking point"])
        assertEquals("not in the clip", values["Lowering"])
        assertEquals("1.42 s", values["Lift time"])
    }
}
