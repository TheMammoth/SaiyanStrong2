package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.SeriesPoint
import com.zudon.app.domain.model.VelocityAtHeight
import com.zudon.app.domain.util.ConfidenceLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class DuoSupportTest {

    private fun rep(
        liftOff: Long, end: Long, mean: Double = 0.30, peak: Double = 0.40, rom: Double = 55.0,
        sticking: Double? = 30.0, eccStart: Long? = null, eccDur: Long? = null,
        series: List<SeriesPoint> = emptyList(),
    ) = RepMetrics(
        liftOffMs = liftOff, concentricEndMs = end, romCm = rom, fullLockoutCm = rom,
        meanConcentricVelocityMs = mean, peakVelocity = VelocityAtHeight(peak, 20.0),
        stickingPoint = sticking?.let { VelocityAtHeight(0.2, it) }, secondPeak = null,
        driftMinCm = -2.0, driftMaxCm = 1.0, eccentricDurationMs = eccDur, peakEccentricVelocityMs = null,
        series = series, eccentricStartMs = eccStart
    )

    @Test
    fun `window covers the later rep, lowering after a deadlift included`() {
        val a = rep(liftOff = 8000, end = 10000)                                  // 2.0 s lift
        val b = rep(liftOff = 3000, end = 4500, eccStart = 4800, eccDur = 1200)   // ends 3.0 s after lift-off
        assertEquals(-DUO_BEFORE_MS..(3000 + DUO_AFTER_MS), duoWindow(a, b))
        assertEquals(8500L, clipTimeAt(500, a))
        assertEquals(3500L, clipTimeAt(500, b))
    }

    @Test
    fun `ghost path is anchored on lift-off and rescaled by both clips' scale`() {
        val b = rep(liftOff = 1000, end = 2000)
        val samplesB = listOf(
            BarPathSample(1000, 100.0, 500.0, stableXPx = 100.0, stableYPx = 500.0),
            BarPathSample(1500, 110.0, 300.0, stableXPx = 110.0, stableYPx = 300.0),
        )
        // B: 2 mm/px, A: 1 mm/px → B's displacement doubles in A's pixels.
        val ghost = ghostPath(samplesB, b, endRelMs = 1000, mPerPxB = 0.002, anchorA = 400.0 to 900.0, mPerPxA = 0.001)
        assertEquals(2, ghost.size)
        assertEquals(400.0, ghost[0].x, 1e-9); assertEquals(900.0, ghost[0].y, 1e-9)
        assertEquals(420.0, ghost[1].x, 1e-9); assertEquals(500.0, ghost[1].y, 1e-9)
        assertEquals(500L, ghost[1].relMs)
    }

    @Test
    fun `signed differences use a true minus and no colour words`() {
        assertEquals("+0.04 m/s", formatSigned(0.04, 2, "m/s"))
        assertEquals("−3 cm", formatSigned(-3.2, 0, "cm"))
        assertEquals("±0 cm", formatSigned(0.2, 0, "cm"))
    }

    @Test
    fun `delta table is B minus A, speed rows hidden when a clip is RED`() {
        val a = rep(liftOff = 0, end = 2000, mean = 0.30, rom = 55.0)
        val b = rep(liftOff = 0, end = 1800, mean = 0.34, rom = 52.0, sticking = null)
        val rows = duoDeltas(a, b, ConfidenceLevel.GREEN, ConfidenceLevel.AMBER)
        assertEquals("+0.04 m/s", rows.first { it.label == "Mean velocity" }.delta)
        assertEquals("−3 cm", rows.first { it.label == "ROM" }.delta)
        assertEquals("—", rows.first { it.label == "Sticking point" }.delta)
        assertEquals("−0.20 s", rows.first { it.label == "Concentric time" }.delta)
        assertEquals("3.0 cm", rows.first { it.label == "Sideways, full width" }.a) // 2 cm to one side, 1 cm to the other
        val red = duoDeltas(a, b, ConfidenceLevel.RED, ConfidenceLevel.GREEN)
        assertEquals("—", red.first { it.label == "Mean velocity" }.delta)
        assertEquals("−0.20 s", red.first { it.label == "Concentric time" }.delta)
    }

    @Test
    fun `velocity-height series keeps only the lift`() {
        val r = rep(
            liftOff = 1000, end = 2000,
            series = listOf(SeriesPoint(500, 0.0, 0.0, 0.0), SeriesPoint(1000, 0.0, 0.1, 0.0), SeriesPoint(2000, 0.5, 0.05, 0.0), SeriesPoint(2300, 0.5, 0.0, 0.0))
        )
        assertEquals(listOf(0.0 to 0.1, 50.0 to 0.05), velocityHeightSeries(r))
    }
}
