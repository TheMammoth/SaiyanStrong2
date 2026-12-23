package com.saiyanstrong.presentation.screens.barpath

import org.junit.Assert.assertEquals
import org.junit.Test

class BarPathReplayContentTest {

    @Test
    fun `a wide video letterboxes top and bottom`() {
        val rect = computeFittedVideoRect(100f, 100f, videoWidthPx = 200, videoHeightPx = 100)
        assertEquals(0f, rect.left, 0.001f)
        assertEquals(100f, rect.width, 0.001f)
        assertEquals(50f, rect.height, 0.001f)
        assertEquals(25f, rect.top, 0.001f)
    }

    @Test
    fun `a tall video pillarboxes left and right`() {
        val rect = computeFittedVideoRect(100f, 100f, videoWidthPx = 100, videoHeightPx = 200)
        assertEquals(0f, rect.top, 0.001f)
        assertEquals(100f, rect.height, 0.001f)
        assertEquals(50f, rect.width, 0.001f)
        assertEquals(25f, rect.left, 0.001f)
    }

    @Test
    fun `degenerate video dimensions fall back to the full container`() {
        val rect = computeFittedVideoRect(120f, 80f, videoWidthPx = 0, videoHeightPx = 0)
        assertEquals(0f, rect.left, 0.001f)
        assertEquals(0f, rect.top, 0.001f)
        assertEquals(120f, rect.width, 0.001f)
        assertEquals(80f, rect.height, 0.001f)
    }
}
