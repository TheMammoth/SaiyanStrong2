package com.zudon.app.presentation.screens.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilmingTest {

    private val film = FilmState()

    @Test
    fun `STOP does nothing in the first second`() {
        film.start(10_000)
        assertFalse(film.stop(10_300))
        assertNull(film.stoppedMs)
        assertEquals(FilmPhase.RECORDING, film.phase)
        assertTrue(film.stop(11_000))
        assertEquals(11_000L, film.stoppedMs)
    }

    @Test
    fun `only the first STOP counts`() {
        film.start(10_000)
        film.stop(15_000)
        assertFalse(film.stop(16_000))
        assertEquals(15_000L, film.stoppedMs)
    }

    @Test
    fun `a new recording forgets the old STOP`() {
        film.start(10_000)
        film.stop(15_000)
        film.phase = FilmPhase.READY
        film.start(20_000)
        assertNull(film.stoppedMs)
    }

    private fun back(step: CaptureStep, phase: FilmPhase = FilmPhase.READY, change: BarPathCaptureUiState.() -> BarPathCaptureUiState = { this }) =
        backAnswer(phase, BarPathCaptureUiState(step = step).change())

    @Test
    fun `back before RECORD, and after a failed recording, just leaves`() {
        assertEquals(BackAnswer.LEAVE, back(CaptureStep.RECORDING))
        assertEquals(BackAnswer.LEAVE, back(CaptureStep.ERROR))
    }

    @Test
    fun `back during the recording asks, and waits while the video is written`() {
        assertEquals(BackAnswer.ASK_STOP, back(CaptureStep.RECORDING, FilmPhase.RECORDING))
        assertEquals(BackAnswer.WAIT, back(CaptureStep.RECORDING, FilmPhase.STOPPING))
    }

    @Test
    fun `back on the page after STOP keeps the video for later`() {
        assertEquals(BackAnswer.LATER, back(CaptureStep.FILMED))
        assertEquals(BackAnswer.WAIT, back(CaptureStep.FILMED) { copy(isKeepingClip = true) })
    }

    @Test
    fun `back from a kept video never asks, and waits while it's saved`() {
        CaptureStep.entries.forEach { assertEquals(BackAnswer.KEEP, clipBackAnswer(BarPathCaptureUiState(step = it))) }
        assertEquals(BackAnswer.WAIT, clipBackAnswer(BarPathCaptureUiState(isSaved = true)))
        assertEquals(BackAnswer.LEAVE, clipBackAnswer(BarPathCaptureUiState(isSaved = true, saveFinished = true)))
    }

    @Test
    fun `little space on the phone`() {
        assertNull(littleSpaceText(1_000_000_000))
        assertEquals("Only 600 MB free, about 5 minutes of video", littleSpaceText(600_000_000))
        assertEquals("Only 130 MB free, about 1 minute of video", littleSpaceText(130_000_000))
        assertEquals("Only 50 MB free, less than a minute of video", littleSpaceText(50_000_000))
    }

    private fun standaloneBack(step: CaptureStep, change: BarPathCaptureUiState.() -> BarPathCaptureUiState = { this }) =
        standaloneBackAnswer(BarPathCaptureUiState(step = step, videoDurationMs = 9_000).change())

    @Test
    fun `a video without a set goes one step back, and asks before it's dropped`() {
        listOf(CaptureStep.RESULTS, CaptureStep.FIX_SCALE, CaptureStep.SCALE, CaptureStep.PROCESSING, CaptureStep.PLAYER)
            .forEach { assertEquals(BackAnswer.STEP_BACK, standaloneBack(it)) }
        assertEquals(BackAnswer.ASK_NEW_VIDEO, standaloneBack(CaptureStep.TRIM))
        // Without a known length there is no trim step.
        assertEquals(BackAnswer.ASK_NEW_VIDEO, standaloneBack(CaptureStep.PLAYER) { copy(videoDurationMs = 0) })
        assertEquals(BackAnswer.LEAVE, standaloneBack(CaptureStep.RECORDING))
        assertEquals(BackAnswer.LEAVE, standaloneBack(CaptureStep.ERROR))
    }

    @Test
    fun `a video without a set waits while it's saved and while the numbers come`() {
        assertEquals(BackAnswer.WAIT, standaloneBack(CaptureStep.RESULTS) { copy(isSaved = true) })
        assertEquals(BackAnswer.LEAVE, standaloneBack(CaptureStep.RESULTS) { copy(isSaved = true, saveFinished = true) })
        assertEquals(BackAnswer.WAIT, standaloneBack(CaptureStep.PROCESSING) { copy(analysisPhase = AnalysisPhase.CALCULATING) })
    }

    @Test
    fun `before the result the numbers are gone, and what was typed stays`() {
        val state = BarPathCaptureUiState(
            step = CaptureStep.RESULTS, videoPath = "a.mp4", weightKgInput = "250", resultLabel = "Deadlift", velocityLossAlert = true
        ).withoutResult()
        assertEquals("a.mp4", state.videoPath)
        assertEquals("250", state.weightKgInput)
        assertNull(state.resultLabel)
        assertFalse(state.velocityLossAlert)
    }

    @Test
    fun `back after STOP keeps a video that was just filmed, and asks on every other step until the result is saved`() {
        assertEquals(BackAnswer.ASK_THROW_AWAY, back(CaptureStep.RECORDING) { copy(isPreparingVideo = true) })
        assertEquals(BackAnswer.LATER, back(CaptureStep.FILMED))
        (CaptureStep.entries - CaptureStep.RECORDING - CaptureStep.ERROR - CaptureStep.FILMED)
            .forEach { assertEquals("$it", BackAnswer.ASK_THROW_AWAY, back(it)) }
        assertEquals(BackAnswer.WAIT, back(CaptureStep.RESULTS) { copy(isSaved = true) })
        assertEquals(BackAnswer.LEAVE, back(CaptureStep.RESULTS) { copy(isSaved = true, saveFinished = true) })
    }
}
