package com.saiyanstrong.presentation.screens.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalysisEtaTest {

    @Test
    fun steadyRateGivesFramesPerSecondAndEta() {
        val eta = AnalysisEta()
        // 30 frames per second for 2 s.
        for (i in 0..20) eta.record(i * 100L, i * 3)
        assertEquals(30.0, eta.framesPerSecond()!!, 1e-9)
        // 300 − 60 = 240 frames left at 30 fps = 8 s.
        assertEquals(8, eta.secondsLeft(60, 300))
    }

    @Test
    fun onlyTheLastWindowCounts() {
        val eta = AnalysisEta(windowMs = 1_000L)
        for (i in 0..10) eta.record(i * 100L, i)                   // 10 fps for the first second
        for (i in 11..30) eta.record(i * 100L, 10 + (i - 10) * 5)  // then 50 fps
        assertEquals(50.0, eta.framesPerSecond()!!, 1e-9)
    }

    @Test
    fun unknownUntilHalfASecondOfData() {
        val eta = AnalysisEta()
        eta.record(0L, 0)
        eta.record(300L, 10)
        assertNull(eta.framesPerSecond())
        assertNull(eta.secondsLeft(10, 100))
    }

    @Test
    fun unknownTotalGivesNoEta() {
        val eta = AnalysisEta()
        for (i in 0..10) eta.record(i * 100L, i * 3)
        assertNull(eta.secondsLeft(30, 0))
    }

    @Test
    fun etaLabelReadsMinutes() {
        assertEquals("about 12 s left", etaLabel(12))
        assertEquals("about 1 min 5 s left", etaLabel(65))
    }
}
