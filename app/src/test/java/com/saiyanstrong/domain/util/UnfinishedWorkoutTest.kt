package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.DraftExercise
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnfinishedWorkoutTest {

    private class Crash : RuntimeException()

    /** The database and the file; both survive a crash. [crashBefore] = the step the app closes at. */
    private class Phone(var file: WorkoutDraft?) {
        val sessions = mutableListOf<Long>()
        var crashBefore: String? = null

        private fun step(name: String) {
            if (crashBefore == name) throw Crash()
        }

        private fun find(startedMs: Long): Long? = sessions.indexOf(startedMs).takeIf { it >= 0 }?.toLong()

        suspend fun finish(startedMs: Long): Long = finishOnce(
            findSaved = { find(startedMs) },
            save = { step("save"); sessions += startedMs; sessions.lastIndex.toLong() },
            deleteDraft = { step("delete"); file = null }
        )

        suspend fun open(): WorkoutDraft? {
            crashBefore = null
            return stillRunning(file, findSaved = { find(it) }, deleteDraft = { file = null })
        }

        suspend fun finishWithCrash(startedMs: Long, before: String) {
            crashBefore = before
            try {
                finish(startedMs)
            } catch (expected: Crash) {
            }
        }
    }

    private val draft = WorkoutDraft(startedMs = 1_000, savedMs = 2_000)

    @Test
    fun `finishing saves once and then deletes the file`() = runBlocking {
        val phone = Phone(draft)
        assertEquals(0L, phone.finish(1_000))
        assertEquals(listOf(1_000L), phone.sessions)
        assertNull(phone.file)
    }

    @Test
    fun `closed before saving, the workout is still running`() = runBlocking {
        val phone = Phone(draft)
        phone.finishWithCrash(1_000, before = "save")
        assertEquals(draft, phone.open())
        assertEquals(emptyList<Long>(), phone.sessions)
        phone.finish(1_000)
        assertEquals(listOf(1_000L), phone.sessions)
    }

    @Test
    fun `closed between saving and deleting, it isn't running any more and is saved once`() = runBlocking {
        val phone = Phone(draft)
        phone.finishWithCrash(1_000, before = "delete")
        assertNull(phone.open())
        assertNull(phone.file)
        assertEquals(listOf(1_000L), phone.sessions)
    }

    @Test
    fun `finishing a saved workout again gives the same session`() = runBlocking {
        val phone = Phone(draft)
        phone.finishWithCrash(1_000, before = "delete")
        phone.crashBefore = null
        assertEquals(0L, phone.finish(1_000))
        assertEquals(0L, phone.finish(1_000))
        assertEquals(listOf(1_000L), phone.sessions)
    }

    @Test
    fun `an unfinished workout is never deleted by opening the app`() = runBlocking {
        val phone = Phone(draft).apply { sessions += 500L }
        assertEquals(draft, phone.open())
        assertEquals(draft, phone.file)
    }

    @Test
    fun `a break counts only when it's long`() {
        val hour = 3_600_000L
        assertEquals(draft, draft.resumedAt(2_000 + 3 * hour))
        assertEquals(4 * hour, draft.resumedAt(2_000 + 4 * hour).pausedMs)
        assertEquals(4 * hour + 10, draft.copy(pausedMs = 10).resumedAt(2_000 + 4 * hour).pausedMs)
        assertEquals(0L, draft.copy(savedMs = 0).resumedAt(9 * hour).pausedMs)
    }

    @Test
    fun `sets and videos are counted over all exercises`() {
        val set = SetLog(setNumber = 1, weightKg = 100.0, reps = 5)
        val workout = draft.copy(exercises = listOf(DraftExercise(1, listOf(set, set.copy(analysisId = 8))), DraftExercise(2, listOf(set)), DraftExercise(3)))
        assertEquals(3, workout.setCount)
        assertEquals(listOf(8L), workout.analysisIds)
    }
}
