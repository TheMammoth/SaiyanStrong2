package com.saiyanstrong.presentation.screens.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoFlashTest {

    @Test
    fun `three frames at 0, 200 and 400 ms, gone after a second`() {
        assertEquals(listOf(0L, 200L, 400L, 1_000L), GO_FRAMES.runningFold(0L) { atMs, frame -> atMs + frame.durationMs })
        assertEquals(1_000L, GO_STILL.single().durationMs)
    }

    @Test
    fun `each is bigger and swaps black and white, the last one fills the screen`() {
        GO_FRAMES.zipWithNext { a, b ->
            assertTrue(b.share > a.share)
            assertTrue(a.isSwapped != b.isSwapped)
        }
        assertEquals(1f, GO_FRAMES.last().share)
        assertEquals(1f, GO_STILL.single().share)
    }

    @Test
    fun `not when the app was opened after the end`() {
        assertTrue(isGoInTime(endsMs = 10_000, nowMs = 10_020))
        assertFalse(isGoInTime(endsMs = 10_000, nowMs = 11_500))
    }
}
