package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedRampTest {
    @Test
    fun `slow is red, fast is green, clamped beyond`() {
        assertEquals(0xFFFF4D4D.toInt(), speedColorArgb(0.0, 1.0))
        assertEquals(0xFFFF4D4D.toInt(), speedColorArgb(0.2, 1.0))
        assertEquals(0xFF5CFF8A.toInt(), speedColorArgb(1.0, 1.0))
        assertEquals(0xFF5CFF8A.toInt(), speedColorArgb(2.0, 1.0))
        assertEquals(0xFF5CFF8A.toInt(), speedColorArgb(-1.0, 1.0))
        assertEquals(0xFFFF4D4D.toInt(), speedColorArgb(0.3, 0.0))
    }

    @Test
    fun `orange and gold in between`() {
        assertEquals(0xFFFF7A1A.toInt(), speedColorArgb(0.45, 1.0))
        assertEquals(0xFFFFC83D.toInt(), speedColorArgb(0.70, 1.0))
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
