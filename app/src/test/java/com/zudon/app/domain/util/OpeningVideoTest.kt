package com.zudon.app.domain.util

import com.zudon.app.domain.model.RecapKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningVideoTest {
    private val weekPr = OpeningTiming.of(RecapKind.WEEK, hasRecord = true)
    private val week = OpeningTiming.of(RecapKind.WEEK, hasRecord = false)
    private val monthPr = OpeningTiming.of(RecapKind.MONTH, hasRecord = true)
    private val month = OpeningTiming.of(RecapKind.MONTH, hasRecord = false)
    private val all = listOf(weekPr, week, monthPr, month)

    @Test
    fun `week and month with and without a PR are the opening and 2 s more`() {
        assertEquals(listOf(334, 316, 478, 457), all.map(OpeningVideo::frames))
        assertEquals(listOf(11, 11, 16, 15), all.map(OpeningVideo::roundSeconds))
        all.forEach { times ->
            val seconds = OpeningVideo.durationUs(times) / 1e6
            assertTrue(seconds >= times.end + 2 - 0.001 && seconds < times.end + 2 + 1 / 30.0 + 0.001)
        }
    }

    @Test
    fun `the sound is exactly as long as the picture`() {
        all.forEach { times -> assertEquals(OpeningVideo.frames(times) / 30.0, OpeningVideo.samples(times, 44_100) / 44_100.0, 1e-9) }
    }

    @Test
    fun `the file stays below 15 MB`() {
        val bytes = OpeningVideo.durationUs(monthPr) / 1e6 * (OpeningVideo.BITS_PER_SECOND + 192_000) / 8
        assertTrue(bytes < 13_000_000)
    }

    @Test
    fun `first the opening, then a quarter of a second change, then only the last picture`() {
        all.forEach { times ->
            listOf(0f, times.hit, times.end).forEach { assertEquals(0f, OpeningVideo.lastPictureShare(times, it), 0f) }
            assertEquals(0.5f, OpeningVideo.lastPictureShare(times, times.end + 0.125f), 0.001f)
            listOf(times.end + 0.26f, times.end + 2f).forEach { assertEquals(1f, OpeningVideo.lastPictureShare(times, it), 0f) }
        }
    }
}
