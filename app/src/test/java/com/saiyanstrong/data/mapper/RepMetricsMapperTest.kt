package com.saiyanstrong.data.mapper

import com.saiyanstrong.data.local.entity.RepDetailColumns
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepMetricsMapperTest {

    private val metrics = RepMetrics(
        liftOffMs = 1090, concentricEndMs = 2010, romCm = 49.8, fullLockoutCm = 50.1,
        meanConcentricVelocityMs = 0.54, peakVelocity = VelocityAtHeight(0.79, 24.6),
        stickingPoint = VelocityAtHeight(0.41, 18.2), secondPeak = null,
        driftMinCm = -2.3, driftMaxCm = 0.4, eccentricDurationMs = 820, peakEccentricVelocityMs = 0.97,
        series = listOf(
            SeriesPoint(1000, 0.0, 0.0, 0.0),
            SeriesPoint(1033, 0.0012345678, 0.0712345678, -0.000123456),
        ),
    )

    @Test
    fun `round trip keeps every metric and the series (to 0_01 mm)`() {
        val back = metrics.toColumns().toRepMetrics(romCm = 49.8, meanConcentricVelocityMs = 0.54, peakVelocityMs = 0.79)!!
        assertEquals(metrics.copy(series = emptyList()), back.copy(series = emptyList()))
        assertEquals(2, back.series.size)
        assertEquals(1033L, back.series[1].tMs)
        assertEquals(0.0012345678, back.series[1].heightM, 1e-5)
        assertEquals(0.0712345678, back.series[1].velocityMs, 1e-5)
        assertEquals(-0.000123456, back.series[1].xM, 1e-5)
    }

    @Test
    fun `rows from before v10 have no details`() {
        assertNull(RepDetailColumns().toRepMetrics(40.0, 0.5, 0.8))
    }
}
