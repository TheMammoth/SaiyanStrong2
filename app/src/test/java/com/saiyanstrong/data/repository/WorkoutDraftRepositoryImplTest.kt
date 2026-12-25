package com.saiyanstrong.data.repository

import com.saiyanstrong.data.draft.WorkoutDraftFile
import com.saiyanstrong.domain.model.DraftExercise
import com.saiyanstrong.domain.model.WorkoutDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class WorkoutDraftRepositoryImplTest {

    @get:Rule
    val temporary = TemporaryFolder()

    private val screen = Any()
    private val draft = WorkoutDraft(startedMs = 1_000, exercises = listOf(DraftExercise(3)))

    private fun repository(replace: ((File, File) -> Unit)? = null) = WorkoutDraftRepositoryImpl(
        if (replace == null) WorkoutDraftFile(temporary.root) else WorkoutDraftFile(temporary.root, replace), now = { 5_000 }
    )

    /** What the app finds after it was closed and opened again. */
    private suspend fun afterRestart() = repository().load()

    @Test
    fun `a saved workout is there after a restart`() = runBlocking {
        repository().apply { takeOver(screen) }.save(screen, draft)
        assertEquals(draft.copy(savedMs = 5_000), afterRestart())
    }

    @Test
    fun `a deleted workout stays away, also when a late save comes in`() = runBlocking {
        val repository = repository().apply { takeOver(screen) }
        repository.save(screen, draft)
        repository.delete(draft.startedMs)
        repository.save(screen, draft.copy(pausedMs = 1))
        assertNull(repository.running.value)
        assertNull(afterRestart())
    }

    @Test
    fun `an older screen can't write over a newer one`() = runBlocking {
        val repository = repository().apply { takeOver(screen) }
        repository.save(screen, draft)
        val newer = Any()
        repository.takeOver(newer)
        repository.save(newer, draft.copy(pausedMs = 2))
        repository.save(screen, draft)
        assertEquals(2L, afterRestart()?.pausedMs)
    }

    @Test
    fun `another workout never replaces an unfinished one`() = runBlocking {
        repository().apply { takeOver(screen) }.save(screen, draft)
        // After a restart, without loading first.
        repository().apply { takeOver(screen) }.save(screen, WorkoutDraft(startedMs = 9_000))
        assertEquals(1_000L, afterRestart()?.startedMs)
    }

    @Test
    fun `deleting another workout leaves this one`() = runBlocking {
        val repository = repository().apply { takeOver(screen) }
        repository.save(screen, draft)
        repository.delete(9_000)
        assertEquals(1_000L, repository.running.value?.startedMs)
        assertEquals(1_000L, afterRestart()?.startedMs)
    }

    @Test
    fun `after throwing one away the next one is saved`() = runBlocking {
        val repository = repository().apply { takeOver(screen) }
        repository.save(screen, draft)
        repository.delete(draft.startedMs)
        repository.save(screen, WorkoutDraft(startedMs = 9_000))
        assertEquals(9_000L, afterRestart()?.startedMs)
    }

    @Test
    fun `a late save can't take the date of a workout that is being finished away`() = runBlocking {
        val repository = repository().apply { takeOver(screen) }
        repository.save(screen, draft)
        repository.saveFinishing(draft.copy(finishDateMs = 1_000))
        repository.save(screen, draft)
        assertEquals(1_000L, afterRestart()?.finishDateMs)
    }

    @Test
    fun `a save that fails keeps the version before and doesn't stop the app`() = runBlocking {
        repository().apply { takeOver(screen) }.save(screen, draft)
        repository(replace = { _, _ -> throw IOException("disk full") }).apply { takeOver(screen) }.save(screen, draft.copy(pausedMs = 3))
        assertEquals(0L, afterRestart()?.pausedMs)
    }

    @Test
    fun `the app starts without a workout when the file is broken, and keeps the file`() = runBlocking {
        File(temporary.root, WorkoutDraftFile.FILE_NAME).writeText("not a workout")
        assertNull(afterRestart())
        assertTrue(File(temporary.root, "workout_draft_broken_1.json").exists())
    }
}
