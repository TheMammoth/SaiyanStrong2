package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.PendingClip
import com.saiyanstrong.domain.util.ClipRules.SetKey
import org.junit.Assert.assertEquals
import org.junit.Test

/** After a backup was restored the sets are new, and the videos look for theirs. */
class ClipRelinkTest {

    private val none = emptyMap<Long, Long>()

    private fun clip(id: Long, setMs: Long, exerciseId: Int = 1, setLogId: Long? = null) =
        PendingClip(id, setLogId, exerciseId, setMs, FilmedClip("$id.mp4", setMs), askMs = 0)

    @Test
    fun `the same exercise at the same time`() =
        assertEquals(mapOf(7L to 70L), ClipRules.relink(listOf(clip(7, setMs = 5)), listOf(SetKey(70, 1, 5), SetKey(71, 1, 6))))

    @Test
    fun `no such set in the backup`() {
        assertEquals(none, ClipRules.relink(listOf(clip(7, setMs = 5)), emptyList()))
        assertEquals(none, ClipRules.relink(listOf(clip(7, setMs = 5)), listOf(SetKey(70, exerciseId = 2, setMs = 5))))
    }

    @Test
    fun `two sets that look the same, or two videos for one set, are not guessed`() {
        assertEquals(none, ClipRules.relink(listOf(clip(7, 5)), listOf(SetKey(70, 1, 5), SetKey(71, 1, 5))))
        assertEquals(none, ClipRules.relink(listOf(clip(7, 5), clip(8, 5)), listOf(SetKey(70, 1, 5))))
    }

    @Test
    fun `a set that has a video, and a video that has a set, stay as they are`() {
        assertEquals(none, ClipRules.relink(listOf(clip(7, 5)), listOf(SetKey(70, 1, 5)), taken = setOf(70)))
        assertEquals(none, ClipRules.relink(listOf(clip(7, 5, setLogId = 60)), listOf(SetKey(70, 1, 5))))
    }
}
