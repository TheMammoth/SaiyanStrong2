package com.saiyanstrong.presentation.screens.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrimStripTest {

    private fun moved(handle: TrimHandle, toMs: Long, startMs: Long = 2_000, endMs: Long = 8_000, durationMs: Long = 10_000) =
        movedTrim(handle, toMs, startMs, endMs, durationMs, minMs = 500)

    @Test
    fun `a handle goes where it is dragged and the other one stays`() {
        assertEquals(3_000L to 8_000L, moved(TrimHandle.START, 3_000))
        assertEquals(2_000L to 5_000L, moved(TrimHandle.END, 5_000))
    }

    @Test
    fun `a handle stops before the other one`() {
        assertEquals(7_500L to 8_000L, moved(TrimHandle.START, 9_000))
        assertEquals(2_000L to 2_500L, moved(TrimHandle.END, 0))
    }

    @Test
    fun `a handle stops at the ends of the video`() {
        assertEquals(0L to 8_000L, moved(TrimHandle.START, -400))
        assertEquals(2_000L to 10_000L, moved(TrimHandle.END, 12_000))
    }

    @Test
    fun `a video shorter than the shortest part stays whole`() {
        assertEquals(0L to 300L, moved(TrimHandle.START, 200, startMs = 0, endMs = 300, durationMs = 300))
        assertEquals(0L to 300L, moved(TrimHandle.END, 100, startMs = 0, endMs = 300, durationMs = 300))
    }

    @Test
    fun `a finger takes the nearest handle within reach`() {
        assertEquals(TrimHandle.START, trimHandleAt(110f, startMiddle = 100f, endMiddle = 140f, reach = 28f))
        assertEquals(TrimHandle.END, trimHandleAt(125f, startMiddle = 100f, endMiddle = 140f, reach = 28f))
        assertNull(trimHandleAt(200f, startMiddle = 100f, endMiddle = 300f, reach = 28f))
    }
}
