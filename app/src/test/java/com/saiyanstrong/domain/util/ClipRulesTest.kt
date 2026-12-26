package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.PendingClip
import org.junit.Assert.assertEquals
import org.junit.Test

class ClipRulesTest {

    private val day = 24L * 60 * 60 * 1000

    private fun clip(id: Long, filmedMs: Long, askMs: Long = ClipRules.firstAskMs(filmedMs)) =
        PendingClip(id, setLogId = id, exerciseId = 1, setMs = filmedMs, FilmedClip("$id.mp4", filmedMs), askMs)

    @Test
    fun `the app asks after 14 days, not before`() {
        val clips = listOf(clip(1, filmedMs = 0), clip(2, filmedMs = day))
        assertEquals(emptyList<PendingClip>(), ClipRules.toAskAbout(clips, nowMs = 14 * day - 1))
        assertEquals(listOf(1L), ClipRules.toAskAbout(clips, nowMs = 14 * day).map { it.id })
        assertEquals(listOf(1L, 2L), ClipRules.toAskAbout(clips, nowMs = 15 * day).map { it.id })
    }

    @Test
    fun `keep them asks again 14 days later`() {
        val kept = clip(1, filmedMs = 0, askMs = 20 * day + ClipRules.ASK_AFTER_MS)
        assertEquals(emptyList<PendingClip>(), ClipRules.toAskAbout(listOf(kept), nowMs = 33 * day))
        assertEquals(listOf(kept), ClipRules.toAskAbout(listOf(kept), nowMs = 34 * day))
    }

    @Test
    fun `a file nobody knows is found, one of the workout or just filmed isn't`() {
        val files = mapOf("workout.mp4" to 10L, "lost.mp4" to 20L, "new.mp4" to 100L)
        assertEquals(setOf("lost.mp4"), ClipRules.withoutOwner(files, known = setOf("workout.mp4"), beforeMs = 100))
    }
}
