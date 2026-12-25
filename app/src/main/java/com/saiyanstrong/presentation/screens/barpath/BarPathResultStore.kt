package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.NewVideoAnalysis
import com.saiyanstrong.domain.model.VideoAnalysisRecord
import com.saiyanstrong.domain.model.VideoAnalysisUpdate
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.util.barpath.AnalysisMediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    )

    /** Returns the analysis id. Files that fail to write are just left out (the numbers still save). */
    suspend fun save(request: SaveRequest): Long = withContext(Dispatchers.IO) {
        val source = request.sourceVideoPath
        val clip = source?.let { mediaStore.saveClip(it, request.trimStartUs, request.trimEndUs) }
        val thumbnail = source?.let { mediaStore.saveThumbnail(it, request.thumbnailAtUs) }
        val track = if (request.samples.isNotEmpty()) mediaStore.saveTrack(request.samples) else null
        val id = barPathRepository.saveVideoAnalysis(
            NewVideoAnalysis(
                setLogId = request.setLogId, exerciseId = request.exerciseId,
                trimStartUs = request.trimStartUs, trimEndUs = request.trimEndUs,
                reps = request.reps, confidence = request.confidence,
                videoPath = clip?.path, thumbnailPath = thumbnail, trackPath = track, videoStartUs = clip?.startUs,
                metersPerPixel = request.metersPerPixel, massKg = request.massKg,
                isPr = request.isPr, isGallery = request.isGallery,
                velocityLoss = request.velocityLoss, rep1MeanVelocityMs = request.rep1MeanVelocityMs
            )
        )
        cleanUp()
        id
    }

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

    class Loaded(val record: VideoAnalysisRecord, val samples: List<BarPathSample>)

    suspend fun load(id: Long): Loaded? = withContext(Dispatchers.IO) {
        val record = barPathRepository.getVideoAnalysis(id) ?: return@withContext null
        val samples = record.trackPath?.let { mediaStore.loadTrack(it) } ?: emptyList()
        Loaded(record, samples)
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
