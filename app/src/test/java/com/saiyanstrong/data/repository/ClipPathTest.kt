package com.saiyanstrong.data.repository

import com.saiyanstrong.data.draft.WorkoutDraftFile
import com.saiyanstrong.data.local.dao.ClipSetRow
import com.saiyanstrong.data.local.dao.PendingClipDao
import com.saiyanstrong.data.local.dao.findSetsAgain
import com.saiyanstrong.data.local.entity.PendingClipEntity
import com.saiyanstrong.domain.model.ClipInfo
import com.saiyanstrong.domain.model.DraftExercise
import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.util.barpath.PendingClipFiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The way of a video: the workout, the set, the analysis. The app can close at every step. */
class ClipPathTest {

    @get:Rule
    val temporary = TemporaryFolder()
    private val dao = FakeClipDao()
    private val clipFolder get() = File(temporary.root, "clips")
    private val recordings get() = File(temporary.root, "recordings").apply { mkdirs() }
    private val draftFolder get() = File(temporary.root, "draft").apply { mkdirs() }

    /** New ones after every "start" of the app; only the files and the database stay. */
    private fun drafts() = WorkoutDraftRepositoryImpl(WorkoutDraftFile(draftFolder), now = { 5_000 })
    private fun clips() = PendingClipRepositoryImpl(PendingClipFiles(clipFolder, recordings), dao, drafts())
    private suspend fun startApp() = clips().apply { tidyUp(beforeMs = 10_000) }

    private suspend fun film(filmedMs: Long = 2_000): FilmedClip {
        val recording = File(recordings, "rec$filmedMs.mp4").apply { writeText("video") }
        return clips().keep(recording.path, ClipInfo(exerciseId = 3, weightKg = 100.0, reps = 5, setMs = filmedMs, filmedMs = filmedMs))!!
    }

    private suspend fun saveWorkout(clip: FilmedClip?, analysisId: Long? = null) {
        val screen = Any()
        val set = SetLog(setNumber = 1, weightKg = 100.0, reps = 5, timestampMs = 2_000, clip = clip, analysisId = analysisId)
        drafts().apply { takeOver(screen) }.save(screen, WorkoutDraft(startedMs = 1_000, exercises = listOf(DraftExercise(3, sets = listOf(set)))))
    }

    @Test
    fun `closed before the workout knew the video - it's in the list without a set`() = runBlocking {
        val clip = film()
        val row = startApp().clips.first().single()
        assertEquals(clip.fileName, row.clip.fileName)
        assertEquals(3, row.exerciseId)
        assertNull(row.setLogId)
    }

    @Test
    fun `closed during the workout - it stays with its set and isn't in the list`() = runBlocking {
        val clip = film()
        saveWorkout(clip)
        assertEquals(emptyList<Any>(), startApp().clips.first())
        assertNotNull(clips().open(clip.fileName))
    }

    @Test
    fun `after Finish it's in the list with its set and its trim`() = runBlocking {
        val clip = film().copy(trimStartMs = 1_000, trimEndMs = 4_000)
        dao.insert(clip.toEntity(setLogId = 70, exerciseId = 3, setMs = 2_000))
        assertEquals(70L, startApp().clips.first().single().setLogId)
        assertEquals(clip, clips().open(clip.fileName)?.clip)
    }

    @Test
    fun `closed between saving the analysis and deleting the video - it goes at the next start`() = runBlocking {
        val clip = film()
        saveWorkout(clip = null, analysisId = 44)
        dao.analysedAt += 2_000L
        startApp()
        assertNull(clips().open(clip.fileName))
        assertEquals(emptyList<Any>(), clips().clips.first())
    }

    @Test
    fun `the same for a video of a finished workout`() = runBlocking {
        val clip = film()
        dao.insert(clip.toEntity(70, 3, 2_000))
        dao.analysedAt += 2_000L
        startApp()
        assertNull(clips().open(clip.fileName))
        assertEquals(emptyList<Any>(), dao.getAll().first())
    }

    @Test
    fun `its set is gone in the database - the video stays, and finds the set again after a restore`() = runBlocking {
        val clip = film()
        dao.insert(clip.toEntity(setLogId = null, exerciseId = 3, setMs = 2_000))
        assertNull(startApp().clips.first().single().setLogId)
        assertTrue(clips().sizeBytes(clip.fileName) > 0)
        dao.sets += ClipSetRow(id = 90, exerciseId = 3, timestampMs = 2_000)
        dao.findSetsAgain()
        assertEquals(90L, clips().clips.first().single().setLogId)
    }

    @Test
    fun `a file that is gone isn't in the list and can't be opened`() = runBlocking {
        val clip = film()
        dao.insert(clip.toEntity(70, 3, 2_000))
        File(clipFolder, clip.fileName).delete()
        assertEquals(emptyList<Any>(), clips().clips.first())
        assertNull(clips().open(clip.fileName))
    }

    @Test
    fun `a video filmed after the app started isn't touched by the start`() = runBlocking {
        film(filmedMs = 20_000)
        assertEquals(emptyList<Any>(), startApp().clips.first())
        assertEquals(1, clipFolder.listFiles { file -> file.extension == "mp4" }?.size)
    }
}

private class FakeClipDao : PendingClipDao {
    private val rows = MutableStateFlow(emptyList<PendingClipEntity>())
    private var nextId = 1L
    val sets = mutableListOf<ClipSetRow>()
    val analysedAt = mutableSetOf<Long>()

    private fun change(isIt: (PendingClipEntity) -> Boolean, to: (PendingClipEntity) -> PendingClipEntity) {
        rows.value = rows.value.map { if (isIt(it)) to(it) else it }
    }

    override suspend fun insert(clip: PendingClipEntity) {
        rows.value = rows.value.filterNot { it.fileName == clip.fileName } + clip.copy(id = nextId++)
    }
    override suspend fun insertIfNew(clip: PendingClipEntity) {
        if (get(clip.fileName) == null) insert(clip)
    }
    override fun getAll(): Flow<List<PendingClipEntity>> = rows.map { list -> list.sortedBy { it.filmedMs } }
    override suspend fun get(fileName: String) = rows.value.firstOrNull { it.fileName == fileName }
    override suspend fun updateTrim(fileName: String, startMs: Long, endMs: Long) =
        change({ it.fileName == fileName }) { it.copy(trimStartMs = startMs, trimEndMs = endMs) }
    override suspend fun updateAsk(fileNames: List<String>, askMs: Long) = change({ it.fileName in fileNames }) { it.copy(askMs = askMs) }
    override suspend fun linkToSet(id: Long, setLogId: Long) = change({ it.id == id }) { it.copy(setLogId = setLogId) }
    override suspend fun changeExerciseOfSet(setLogId: Long, exerciseId: Int) = change({ it.setLogId == setLogId }) { it.copy(exerciseId = exerciseId) }
    override suspend fun delete(fileName: String) {
        rows.value = rows.value.filterNot { it.fileName == fileName }
    }
    override suspend fun getSetsAtClipTimes(): List<ClipSetRow> =
        sets.filter { set -> rows.value.any { it.setLogId == null && it.setMs == set.timestampMs } }
    override suspend fun isAnalysed(filmedMs: Long, inWorkout: List<Long>) = filmedMs in analysedAt
}
