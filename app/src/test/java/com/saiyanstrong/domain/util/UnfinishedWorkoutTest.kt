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
        /** The dates of the workouts; the place is the id. */
        val sessions = mutableListOf<Long>()
        var crashBefore: String? = null

        private fun step(name: String) {
            if (crashBefore == name) throw Crash()
        }

        private fun find(dateMs: Long): Long? = sessions.indexOf(dateMs).takeIf { it >= 0 }?.toLong()

        suspend fun finish(draft: WorkoutDraft): Long = finishOnce(
            draft, inFile = file, findSaved = { find(it) }, mark = { step("mark"); file = it },
            save = { step("save"); sessions += it; sessions.lastIndex.toLong() },
            deleteDraft = { step("delete"); file = null }
        )

        suspend fun open(): WorkoutDraft? {
            crashBefore = null
            return stillRunning(file, findSaved = { find(it) }, deleteDraft = { file = null })
        }

        suspend fun finishWithCrash(draft: WorkoutDraft, before: String) {
            crashBefore = before
            try {
                finish(draft)
            } catch (expected: Crash) {
            }
        }
    }

    private val draft = WorkoutDraft(startedMs = 1_000, savedMs = 2_000)
    /** The user moved its start. */
    private val moved = draft.copy(pickedStartMs = 400)

    @Test
    fun `finishing saves once, with the start the user sees, and then deletes the file`() = runBlocking {
        listOf(draft to 1_000L, moved to 400L).forEach { (workout, dateMs) ->
            val phone = Phone(workout)
            assertEquals(0L, phone.finish(workout))
            assertEquals(listOf(dateMs), phone.sessions)
            assertNull(phone.file)
        }
    }

    @Test
    fun `closed before saving, the workout is still running and is saved once`() = runBlocking {
        listOf("mark", "save").forEach { step ->
            val phone = Phone(moved)
            phone.finishWithCrash(moved, before = step)
            assertEquals(moved, phone.open()?.copy(finishDateMs = null))
            assertEquals(emptyList<Long>(), phone.sessions)
            phone.finish(moved)
            assertEquals(listOf(400L), phone.sessions)
        }
    }

    @Test
    fun `closed between saving and deleting, it isn't running any more and is saved once`() = runBlocking {
        listOf(draft to 1_000L, moved to 400L).forEach { (workout, dateMs) ->
            val phone = Phone(workout)
            phone.finishWithCrash(workout, before = "delete")
            assertNull(phone.open())
            assertNull(phone.file)
            assertEquals(listOf(dateMs), phone.sessions)
        }
    }

    @Test
    fun `finishing again before the file is gone gives the same session`() = runBlocking {
        val phone = Phone(moved)
        phone.finishWithCrash(moved, before = "delete")
        phone.crashBefore = null
        assertEquals(0L, phone.finish(moved))
        assertEquals(listOf(400L), phone.sessions)
    }

    @Test
    fun `the start is changed after a crash, and it's still saved once`() = runBlocking {
        val phone = Phone(moved)
        phone.finishWithCrash(moved, before = "save")
        val again = checkNotNull(phone.open()).copy(pickedStartMs = 300)
        phone.finish(again)
        assertEquals(listOf(300L), phone.sessions)
    }

    @Test
    fun `two workouts with the same picked start are both saved`() = runBlocking {
        val phone = Phone(moved).apply { sessions += 400L }
        assertEquals(1L, phone.finish(moved))
        assertEquals(listOf(400L, 401L), phone.sessions)
    }

    @Test
    fun `with the same picked start as another one, a crash still saves it once`() = runBlocking {
        val phone = Phone(moved).apply { sessions += 400L }
        assertEquals(moved, phone.open())
        phone.finishWithCrash(moved, before = "delete")
        assertNull(phone.open())
        assertEquals(listOf(400L, 401L), phone.sessions)
    }

    @Test
    fun `a file that v0-132-0 left after saving isn't a running workout`() = runBlocking {
        val phone = Phone(draft).apply { sessions += 1_000L }
        assertNull(phone.open())
        assertNull(phone.file)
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
