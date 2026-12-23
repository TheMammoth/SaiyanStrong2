package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.TrackedFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarPathTrackPlaybackContentTest {

    // ── screenToVideoPx ──────────────────────────────────────────────────────────────

    @Test
    fun `tap at the center of a matched-aspect video maps to the video center`() {
        // 100x100 container, 100x100 video → rect fills the container, no letterbox.
        val (vx, vy) = screenToVideoPx(50f, 50f, 100f, 100f, 200, 200)!!
        assertEquals(100f, vx, 1e-3f)
        assertEquals(100f, vy, 1e-3f)
    }

    @Test
    fun `tap in the letterbox margin returns null`() {
        // 100x100 container, 200x100 video (wider) → full width, 50px tall band centered:
        // rect top = 25, height = 50. A tap at y=5 is in the top letterbox margin.
        assertNull(screenToVideoPx(50f, 5f, 100f, 100f, 200, 100))
    }

    @Test
    fun `tap inside the fitted rect of a letterboxed video maps into the image`() {
        // Same 200x100 video in 100x100: rect = (0,25,100,50). Tap at the rect's top-left corner.
        val (vx, vy) = screenToVideoPx(0f, 25f, 100f, 100f, 200, 100)!!
        assertEquals(0f, vx, 1e-3f)
        assertEquals(0f, vy, 1e-3f)
        // Bottom-right of the fitted rect maps to the video's bottom-right.
        val (vx2, vy2) = screenToVideoPx(100f, 75f, 100f, 100f, 200, 100)!!
        assertEquals(200f, vx2, 1e-3f)
        assertEquals(100f, vy2, 1e-3f)
    }

    @Test
    fun `degenerate dimensions return null`() {
        assertNull(screenToVideoPx(10f, 10f, 100f, 100f, 0, 100))
        assertNull(screenToVideoPx(10f, 10f, 0f, 100f, 100, 100))
    }

    // ── smoothedFramePoints (replay path) ──────────────────────────────────────────────

    private fun frames(vararg xy: Pair<Double, Double>): List<TrackedFrame> =
        xy.mapIndexed { i, (x, y) -> TrackedFrame(i * 100L, x, y, 0.0) }

    @Test
    fun `frame smoothing returns a short series unchanged`() {
        val f = frames(0.0 to 0.0, 10.0 to 10.0)
        assertEquals(listOf(0.0 to 0.0, 10.0 to 10.0), smoothedFramePoints(f))
    }

    @Test
    fun `frame smoothing pulls a jittery point toward its neighbors and stays index-aligned`() {
        val f = frames(0.0 to 0.0, 1.0 to 0.0, 2.0 to 100.0, 3.0 to 0.0, 4.0 to 0.0)
        val smoothed = smoothedFramePoints(f, window = 5)
        assertTrue("spike should be smoothed down, was ${smoothed[2].second}", smoothed[2].second < 40.0)
        assertEquals(f.size, smoothed.size)
    }
}
