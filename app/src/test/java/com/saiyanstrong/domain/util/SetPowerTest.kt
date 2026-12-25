package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.VideoAnalysisSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetPowerTest {

    private fun video(level: ConfidenceLevel? = ConfidenceLevel.GREEN, kg: Double? = 250.0, watts: Double? = 662.0) =
        VideoAnalysisSummary(id = 1, setLogId = 1, thumbnailPath = null, isPr = false, confidence = level, massKg = kg, meanPowerWatts = watts)

    @Test
    fun `measured is shown, estimated is marked, path only is hidden`() {
        assertEquals(SetPower(662.0, estimated = false), powerOf(video(), 250.0))
        assertEquals(SetPower(662.0, estimated = true), powerOf(video(ConfidenceLevel.AMBER), 250.0))
        assertNull(powerOf(video(ConfidenceLevel.RED), 250.0))
    }

    @Test
    fun `no video, no level, no weight - no power`() {
        assertNull(powerOf(null, 250.0))
        assertEquals(MetricDisplay.Hidden(REASON_LEVEL_UNKNOWN), powerDisplay(video(level = null), 250.0))
        assertEquals(MetricDisplay.Hidden(REASON_NEEDS_WEIGHT), powerDisplay(video(kg = 0.0, watts = 0.0), 250.0))
        assertNull(powerOf(video(kg = null), 250.0))
        assertNull(powerOf(video(watts = null), 250.0))
    }

    @Test
    fun `a weight changed after the video hides the power, rounding doesn't`() {
        assertEquals(MetricDisplay.Hidden(REASON_WEIGHT_CHANGED), powerDisplay(video(), 240.0))
        assertNull(powerOf(video(), 250.5))
        assertEquals(SetPower(662.0, estimated = false), powerOf(video(kg = 82.4567), 82.5))
    }

    @Test
    fun `strongest is the highest number, also when it's estimated`() {
        val sets = listOf(video(watts = 600.0), video(ConfidenceLevel.AMBER, watts = 700.0), video(ConfidenceLevel.RED, watts = 900.0))
        assertEquals(sets[1] to SetPower(700.0, estimated = true), sets.strongest { powerOf(it, 250.0) })
        assertNull(emptyList<VideoAnalysisSummary>().strongest { powerOf(it, 250.0) })
    }
}
