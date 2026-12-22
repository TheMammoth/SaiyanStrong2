package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedRampTest {
    @Test
    fun `ramp ends are pale gold and deep orange, clamped beyond`() {
        assertEquals(0xFFFFF0C2.toInt(), speedColorArgb(0.0, 0.4))
        assertEquals(0xFFD9480F.toInt(), speedColorArgb(0.4, 0.4))
        assertEquals(0xFFD9480F.toInt(), speedColorArgb(0.9, 0.4))
        assertEquals(0xFFD9480F.toInt(), speedColorArgb(-0.4, 0.4))
        assertEquals(0xFFF5A623.toInt(), speedColorArgb(0.2, 0.4))
        assertEquals(0xFFFFF0C2.toInt(), speedColorArgb(0.3, 0.0))
    }

    @Test
    fun `segment speed comes from the rep series, null outside`() {
        val rep = RepMetrics(
            liftOffMs = 1000, concentricEndMs = 2000, romCm = 50.0, fullLockoutCm = 50.0, meanConcentricVelocityMs = 0.3,
            peakVelocity = VelocityAtHeight(0.4, 20.0, 1500), stickingPoint = null, secondPeak = null,
            driftMinCm = 0.0, driftMaxCm = 0.0, eccentricDurationMs = null, peakEccentricVelocityMs = null,
            series = listOf(SeriesPoint(1000, 0.0, 0.1, 0.0), SeriesPoint(1500, 0.2, 0.4, 0.0), SeriesPoint(2000, 0.5, -0.2, 0.0)),
        )
        assertEquals(0.4 to 0.4, segmentSpeed(1490, listOf(rep)))
        assertEquals(0.2 to 0.4, segmentSpeed(2000, listOf(rep)))
        assertNull(segmentSpeed(5000, listOf(rep)))
    }
}
