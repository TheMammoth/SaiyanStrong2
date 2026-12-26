package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.NewVideoAnalysis
import com.saiyanstrong.domain.model.VideoAnalysisRecord
import com.saiyanstrong.domain.model.VideoAnalysisUpdate
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.TransactionRunner
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.util.barpath.AnalysisMediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * Saves an analysed video with what's needed to reopen it (trimmed clip, thumbnail, tracked path,
 * scale and load), and loads it back. Files go through [AnalysisMediaStore]; rows through
 * [BarPathRepository].
 */
class BarPathResultStore @Inject constructor(
    private val mediaStore: AnalysisMediaStore,
    private val barPathRepository: BarPathRepository,
    private val workoutDraftRepository: WorkoutDraftRepository,
    private val transactionRunner: TransactionRunner,
) {
    class SaveRequest(
        val setLogId: Long?,
        val exerciseId: Int,
        val sourceVideoPath: String?,
        val trimStartUs: Long,
        val trimEndUs: Long,
        /** Where the thumbnail is taken (source video time, µs): the best rep's lift-off. */
        val thumbnailAtUs: Long,
        val samples: List<BarPathSample>,
        val reps: List<BarPathAnalysis>,
        val confidence: MeasurementConfidence?,
        val metersPerPixel: Double,
        val massKg: Double,
        val isPr: Boolean,
        val isGallery: Boolean,
        val velocityLoss: Double? = null,
        val rep1MeanVelocityMs: Double? = null,
        val createdAtMs: Long? = null,
    )

    /**
     * For a video that was kept for later: everything is saved, or nothing. It throws when the video or its track can't be written (a
     * full phone), so the whole video is only deleted when the trimmed one is there. [createSet] = makes the set of a video without one.
     */
    suspend fun saveWhole(request: SaveRequest, createSet: (suspend () -> Long?)?): Long = withContext(Dispatchers.IO) {
        val files = write(request)
        try {
            if (files.clip == null || files.track == null || !mediaStore.isWhole(files.clip.path)) throw IOException("The video can't be saved")
            transactionRunner.run {
                val setLogId = if (createSet == null) request.setLogId else createSet()
                // Without a set (its exercise is gone) it has to count as a video of its own, or it would be tidied away.
                insert(request, files, setLogId, isGallery = createSet != null && setLogId == null)
            }
        } catch (t: Throwable) {
            mediaStore.delete(files.clip?.path, files.thumbnail, files.track)
            throw t
        }.also { cleanUp() }
    }

    /** Returns the analysis id. Files that fail to write are just left out (the numbers still save). */
    suspend fun save(request: SaveRequest): Long = withContext(Dispatchers.IO) {
        insert(request, write(request), request.setLogId, request.isGallery).also { cleanUp() }
    }

    private class Files(val clip: AnalysisMediaStore.SavedClip?, val thumbnail: String?, val track: String?)

    private fun write(request: SaveRequest): Files {
        val source = request.sourceVideoPath
        return Files(
            clip = source?.let { mediaStore.saveClip(it, request.trimStartUs, request.trimEndUs) },
            thumbnail = source?.let { mediaStore.saveThumbnail(it, request.thumbnailAtUs) },
            track = if (request.samples.isNotEmpty()) mediaStore.saveTrack(request.samples) else null
        )
    }

    private suspend fun insert(request: SaveRequest, files: Files, setLogId: Long?, isGallery: Boolean): Long = barPathRepository.saveVideoAnalysis(
        NewVideoAnalysis(
            setLogId = setLogId, exerciseId = request.exerciseId,
            trimStartUs = request.trimStartUs, trimEndUs = request.trimEndUs,
            reps = request.reps, confidence = request.confidence,
            videoPath = files.clip?.path, thumbnailPath = files.thumbnail, trackPath = files.track, videoStartUs = files.clip?.startUs,
            metersPerPixel = request.metersPerPixel, massKg = request.massKg,
            isPr = request.isPr, isGallery = isGallery,
            velocityLoss = request.velocityLoss, rep1MeanVelocityMs = request.rep1MeanVelocityMs, createdAtMs = request.createdAtMs
        )
    )

    /** Saves the corrected numbers of analysis [id] in place, with its track (which holds the camera angle). */
    suspend fun update(
        id: Long, samples: List<BarPathSample>, reps: List<BarPathAnalysis>, confidence: MeasurementConfidence?,
        metersPerPixel: Double, velocityLoss: Double?, rep1MeanVelocityMs: Double?,
    ): Boolean = withContext(Dispatchers.IO) {
        val track = mediaStore.saveTrack(samples) ?: return@withContext false
        val updated = barPathRepository.updateVideoAnalysis(
            VideoAnalysisUpdate(id, reps, confidence, track, metersPerPixel, velocityLoss, rep1MeanVelocityMs)
        )
        cleanUp() // the old track, or the new one when there was nothing to update
        updated
    }

    /** [bestRep] = the saved numbers, only read when the video or its track isn't on this phone (a restored backup). */
    class Loaded(val record: VideoAnalysisRecord, val samples: List<BarPathSample>, val bestRep: BarPathAnalysis?)

    suspend fun load(id: Long): Loaded? = withContext(Dispatchers.IO) {
        val record = barPathRepository.getVideoAnalysis(id) ?: return@withContext null
        val samples = record.trackPath?.let { mediaStore.loadTrack(it) } ?: emptyList()
        val isVideoMissing = record.videoPath != null && (samples.size < 2 || !mediaStore.isThere(record.videoPath))
        Loaded(record, samples, bestRep = if (isVideoMissing) barPathRepository.getBestRep(id) else null)
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        barPathRepository.deleteVideoAnalysis(id)
        cleanUp()
    }

    /** Removes files of deleted analyses/sets, and workout analyses whose workout was never saved
     * (older than a day). The videos of a workout that is still running stay. */
    suspend fun cleanUp() = withContext(Dispatchers.IO) {
        runCatching {
            val aDayAgo = System.currentTimeMillis() - STALE_MS
            val inUse = barPathRepository.pruneAndListMediaPaths(minOf(aDayAgo, workoutDraftRepository.load()?.startedMs ?: aDayAgo))
            mediaStore.deleteUnreferenced(inUse)
        }
    }

    private companion object {
        const val STALE_MS = 24L * 60 * 60 * 1000
    }
}
