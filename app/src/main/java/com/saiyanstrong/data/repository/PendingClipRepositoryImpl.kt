package com.saiyanstrong.data.repository

import android.content.Context
import com.saiyanstrong.data.local.dao.PendingClipDao
import com.saiyanstrong.data.local.dao.findSetsAgain
import com.saiyanstrong.data.local.entity.PendingClipEntity
import com.saiyanstrong.domain.model.ClipInfo
import com.saiyanstrong.domain.model.FilmedClip
import com.saiyanstrong.domain.model.OpenedClip
import com.saiyanstrong.domain.model.PendingClip
import com.saiyanstrong.domain.repository.PendingClipRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.util.ClipRules
import com.saiyanstrong.util.barpath.PendingClipFiles
import com.saiyanstrong.util.barpath.RecordingCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingClipRepositoryImpl internal constructor(
    private val files: PendingClipFiles, private val dao: PendingClipDao, private val drafts: WorkoutDraftRepository
) : PendingClipRepository {

    // Android's own backup skips this folder, and "Clear cache" doesn't touch it.
    @Inject constructor(@ApplicationContext context: Context, dao: PendingClipDao, drafts: WorkoutDraftRepository) :
        this(PendingClipFiles(File(context.noBackupFilesDir, "pending_clips"), RecordingCache.dirOf(context)), dao, drafts)

    override val clips: Flow<List<PendingClip>> = dao.getAll()
        .map { rows -> rows.map { it.toDomain() }.filter { files.video(it.clip.fileName).exists() } }
        .flowOn(Dispatchers.IO)

    override suspend fun keep(videoPath: String, info: ClipInfo): FilmedClip? = onDisk {
        files.moveIn(File(videoPath), info)?.let { FilmedClip(it, info.filmedMs) }
    }

    override suspend fun release(fileName: String): String? = onDisk { files.moveOut(fileName)?.absolutePath }

    override suspend fun open(fileName: String): OpenedClip? = onDisk {
        val video = files.video(fileName).takeIf { it.exists() } ?: return@onDisk null
        val info = files.readInfo(fileName)
        val row = dao.get(fileName)?.toDomain()
        val clip = row?.clip ?: drafts.load()?.clips?.firstOrNull { it.fileName == fileName }
            ?: FilmedClip(fileName, info?.filmedMs ?: video.lastModified())
        // Without its small file the video can still be analysed, only the lean of the phone isn't known.
        OpenedClip(
            video.absolutePath, clip,
            info ?: ClipInfo(row?.exerciseId ?: -1, weightKg = 0.0, reps = 0, setMs = row?.setMs ?: clip.filmedMs, filmedMs = clip.filmedMs)
        )
    }

    override suspend fun saveTrim(fileName: String, startMs: Long, endMs: Long) = dao.updateTrim(fileName, startMs, endMs)

    override suspend fun askLater(fileNames: List<String>, nowMs: Long) = dao.updateAsk(fileNames, nowMs + ClipRules.ASK_AFTER_MS)

    override suspend fun delete(fileName: String) = onDisk {
        files.delete(fileName)
        dao.delete(fileName)
    }

    override fun sizeBytes(fileName: String): Long = files.video(fileName).length()

    override fun freeBytes(): Long = files.freeBytes()

    override suspend fun tidyUp(beforeMs: Long) = onDisk {
        files.finishDeletes()
        val infos = files.all()
        // First the workout, then the database: a clip goes from the one to the other, never back.
        val draft = drafts.load()
        val inWorkout = draft?.clips.orEmpty().map { it.fileName }.toSet()
        ClipRules.withoutOwner(infos.mapValues { it.value.filmedMs }, inWorkout, beforeMs).filter { dao.get(it) == null }.forEach { fileName ->
            val info = infos.getValue(fileName)
            // The app closed between saving its analysis and deleting it.
            if (dao.isAnalysed(info.filmedMs, draft?.analysisIds.orEmpty())) delete(fileName)
            else dao.insertIfNew(FilmedClip(fileName, info.filmedMs).toEntity(setLogId = null, info.exerciseId, info.setMs))
        }
        // The same for one that was already in the list.
        dao.getAll().first().filter { it.filmedMs < beforeMs && dao.isAnalysed(it.filmedMs, emptyList()) }.forEach { delete(it.fileName) }
        dao.findSetsAgain()
    }

    /** To the end, also when the screen closes. */
    private suspend fun <T> onDisk(block: suspend () -> T): T = withContext(NonCancellable + Dispatchers.IO) { block() }
}

internal fun FilmedClip.toEntity(setLogId: Long?, exerciseId: Int, setMs: Long) = PendingClipEntity(
    setLogId = setLogId, exerciseId = exerciseId, setMs = setMs, fileName = fileName, filmedMs = filmedMs,
    trimStartMs = trimStartMs, trimEndMs = trimEndMs, askMs = ClipRules.firstAskMs(filmedMs)
)

internal fun PendingClipEntity.toDomain() =
    PendingClip(id, setLogId, exerciseId, setMs, FilmedClip(fileName, filmedMs, trimStartMs, trimEndMs), askMs)
