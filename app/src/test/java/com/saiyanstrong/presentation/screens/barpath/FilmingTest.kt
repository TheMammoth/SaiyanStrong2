package com.saiyanstrong.presentation.screens.barpath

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
    fun `back after STOP asks on every step until the result is saved`() {
        assertEquals(BackAnswer.ASK_THROW_AWAY, back(CaptureStep.RECORDING) { copy(isPreparingVideo = true) })
        (CaptureStep.entries - CaptureStep.RECORDING - CaptureStep.ERROR).forEach { assertEquals(BackAnswer.ASK_THROW_AWAY, back(it)) }
        assertEquals(BackAnswer.WAIT, back(CaptureStep.RESULTS) { copy(isSaved = true) })
        assertEquals(BackAnswer.LEAVE, back(CaptureStep.RESULTS) { copy(isSaved = true, saveFinished = true) })
    }
}
