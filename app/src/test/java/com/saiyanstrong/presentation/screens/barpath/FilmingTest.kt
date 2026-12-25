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
}
