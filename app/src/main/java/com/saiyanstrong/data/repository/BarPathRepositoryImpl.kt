package com.saiyanstrong.data.repository

import androidx.room.withTransaction
import com.saiyanstrong.data.local.AppDatabase
import com.saiyanstrong.data.local.dao.AnalysisSummaryRow
import com.saiyanstrong.data.local.dao.BarPathMetricsDao
import com.saiyanstrong.data.local.dao.VideoAnalysisDao
import com.saiyanstrong.data.local.entity.VideoAnalysisEntity
import com.saiyanstrong.data.local.entity.BarPathMetricsEntity
import com.saiyanstrong.data.mapper.toColumns
import com.saiyanstrong.data.mapper.toRepMetrics
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.VelocityZone
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.TimestampedBarPathAnalysis
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.model.NewVideoAnalysis
import com.saiyanstrong.domain.model.SavedVideoRep
import com.saiyanstrong.domain.model.VideoAnalysisRecord
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.VideoAnalysisUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.Calendar
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BarPathRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val barPathMetricsDao: BarPathMetricsDao,
    private val videoAnalysisDao: VideoAnalysisDao,
    private val exerciseDao: com.saiyanstrong.data.local.dao.ExerciseDao,
    private val mediaStore: com.saiyanstrong.util.barpath.AnalysisMediaStore,
) : BarPathRepository {

    override suspend fun saveVideoAnalysis(analysis: NewVideoAnalysis): Long {
        val now = analysis.createdAtMs ?: System.currentTimeMillis()
        val setLogId = analysis.setLogId
        val confidence = analysis.confidence
        return appDatabase.withTransaction {
            if (setLogId != null) {
                // One analysis per set: replace the old one (and its reps, incl. pre-v12 rows).
                barPathMetricsDao.deleteForSetLog(setLogId)
                videoAnalysisDao.deleteForSetLog(setLogId)
            }
            val analysisId = videoAnalysisDao.insert(
                VideoAnalysisEntity(
                    setLogId = setLogId, exerciseId = analysis.exerciseId, createdAtMs = now,
                    videoPath = analysis.videoPath,
                    trimStartUs = analysis.trimStartUs, trimEndUs = analysis.trimEndUs,
                    confidenceLevel = confidence?.level?.name, camShiftPct = confidence?.camShiftPct,
                    rejectedFrac = confidence?.rejectedFrac, medianInliers = confidence?.medianInliers,
                    thumbnailPath = analysis.thumbnailPath, trackPath = analysis.trackPath,
                    videoStartUs = analysis.videoStartUs, metersPerPixel = analysis.metersPerPixel,
                    massKg = analysis.massKg, isPr = analysis.isPr, isGallery = analysis.isGallery,
                    velocityLoss = analysis.velocityLoss, rep1MeanVelocityMs = analysis.rep1MeanVelocityMs
                )
            )
            barPathMetricsDao.insertAll(analysis.reps.map { it.toEntity(setLogId, analysis.exerciseId, now, analysisId) })
            analysisId
        }
    }

    override suspend fun updateVideoAnalysis(update: VideoAnalysisUpdate): Boolean = appDatabase.withTransaction {
        val saved = videoAnalysisDao.getById(update.id) ?: return@withTransaction false
        val confidence = update.confidence
        videoAnalysisDao.update(
            saved.copy(
                confidenceLevel = confidence?.level?.name, camShiftPct = confidence?.camShiftPct,
                rejectedFrac = confidence?.rejectedFrac, medianInliers = confidence?.medianInliers,
                trackPath = update.trackPath, metersPerPixel = update.metersPerPixel,
                velocityLoss = update.velocityLoss, rep1MeanVelocityMs = update.rep1MeanVelocityMs
            )
        )
        barPathMetricsDao.deleteForAnalysis(saved.id)
        barPathMetricsDao.insertAll(update.reps.map { it.toEntity(saved.setLogId, saved.exerciseId, saved.createdAtMs, saved.id) })
        true
    }

    override suspend fun getVideoAnalysis(id: Long): VideoAnalysisRecord? =
        videoAnalysisDao.getById(id)?.let { e ->
            VideoAnalysisRecord(
                id = e.id, setLogId = e.setLogId, exerciseId = e.exerciseId, videoPath = e.videoPath,
                trackPath = e.trackPath, videoStartUs = e.videoStartUs ?: 0L,
                trimStartUs = e.trimStartUs, trimEndUs = e.trimEndUs,
                metersPerPixel = e.metersPerPixel, massKg = e.massKg, isPr = e.isPr,
                createdAtMs = e.createdAtMs, isGallery = e.isGallery,
                confidence = ConfidenceLevel.entries.firstOrNull { it.name == e.confidenceLevel }?.let {
                    MeasurementConfidence(it, e.camShiftPct ?: 0.0, e.rejectedFrac ?: 0.0, e.medianInliers ?: 0)
                }
            )
        }

    override suspend fun changeExercise(id: Long, exerciseId: Int) = appDatabase.withTransaction {
        videoAnalysisDao.changeExercise(id, exerciseId)
        barPathMetricsDao.changeExercise(id, exerciseId)
    }

    override suspend fun updateChecks(id: Long, isPr: Boolean, confidence: com.saiyanstrong.domain.util.MeasurementConfidence?) =
        appDatabase.withTransaction {
            val saved = videoAnalysisDao.getById(id) ?: return@withTransaction
            val checked = if (confidence == null) saved else saved.copy(
                confidenceLevel = confidence.level.name, camShiftPct = confidence.camShiftPct,
                rejectedFrac = confidence.rejectedFrac, medianInliers = confidence.medianInliers
            )
            videoAnalysisDao.update(checked.copy(isPr = isPr))
        }

    override fun getAnalysisSummariesForSets(setLogIds: List<Long>): Flow<Map<Long, VideoAnalysisSummary>> {
        if (setLogIds.isEmpty()) return flowOf(emptyMap())
        return videoAnalysisDao.getSummariesForSets(setLogIds).map { list -> list.associate { it.setLogId!! to it.toSummary() } }
    }

    override fun getAnalysisSummaries(ids: List<Long>): Flow<Map<Long, VideoAnalysisSummary>> {
        if (ids.isEmpty()) return flowOf(emptyMap())
        return videoAnalysisDao.getSummaries(ids).map { list -> list.associate { it.id to it.toSummary() } }
    }

    override fun getDuoCandidates(exerciseId: Int): Flow<List<com.saiyanstrong.domain.model.DuoCandidate>> =
        videoAnalysisDao.getDuoCandidates(exerciseId).map { rows ->
            // After a restore on another phone the numbers are there and the videos aren't.
            rows.filter { mediaStore.isThere(it.videoPath) && mediaStore.isThere(it.trackPath) }
                .map { com.saiyanstrong.domain.model.DuoCandidate(it.id, it.createdAtMs, it.massKg, it.meanVelocityMs) }
        }.flowOn(kotlinx.coroutines.Dispatchers.IO)

    override suspend fun getBestRep(analysisId: Long): BarPathAnalysis? = barPathMetricsDao.getBestRep(analysisId)?.toDomain()

    override suspend fun getPreviousSameWeight(
        exerciseId: Int, massKg: Double, excludeId: Long, beforeMs: Long, styleIds: Set<Long?>?,
    ): com.saiyanstrong.domain.model.PreviousSetSpeed? {
        val tol = com.saiyanstrong.domain.util.SAME_WEIGHT_TOLERANCE_KG
        return videoAnalysisDao.getPreviousSameWeight(exerciseId, massKg - tol, massKg + tol, excludeId, beforeMs)
            .firstOrNull { styleIds == null || (!it.pending && it.styleId in styleIds) }
            ?.let { com.saiyanstrong.domain.model.PreviousSetSpeed(it.rep1MeanVelocityMs, it.createdAtMs) }
    }

    override suspend fun getLoadVelocityPoints(
        exerciseId: Int, sinceMs: Long, styleIds: Set<Long?>?,
    ): List<com.saiyanstrong.domain.util.LoadVelocityPoint> =
        videoAnalysisDao.getLoadVelocityRows(exerciseId, sinceMs)
            .filter { styleIds == null || (!it.pending && it.styleId in styleIds) }
            .map { com.saiyanstrong.domain.util.LoadVelocityPoint(it.loadKg, it.velocityMs) }

    override suspend fun getHeavyAnalyses(
        exerciseId: Int, sinceMs: Long, minKg: Double, styleIds: Set<Long?>, limit: Int
    ): List<com.saiyanstrong.domain.model.HeavyAnalysis> =
        videoAnalysisDao.getHeavyRows(exerciseId, sinceMs, minKg)
            .filter { !it.pending && it.styleId in styleIds }.take(limit)
            .map { com.saiyanstrong.domain.model.HeavyAnalysis(it.massKg, it.trackPath, it.metersPerPixel, it.stickingCm, it.romCm) }

    override suspend fun loadTrack(trackPath: String): List<com.saiyanstrong.domain.model.BarPathSample>? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { mediaStore.loadTrack(trackPath) }

    override suspend fun getRpe10SingleVelocities(exerciseId: Int, styleIds: Set<Long?>?): List<Double> =
        videoAnalysisDao.getRpe10SingleVelocities(exerciseId)
            .filter { styleIds == null || it.styleId in styleIds }.map { it.velocityMs }

    override suspend fun getRecapAnalyses(): List<com.saiyanstrong.domain.model.RecapAnalysis> {
        val names = exerciseDao.getAll().first().associate { it.id to it.name }
        return videoAnalysisDao.getRecapRows().map { r ->
            com.saiyanstrong.domain.model.RecapAnalysis(
                createdAtMs = r.createdAtMs, exerciseId = r.exerciseId, exerciseName = names[r.exerciseId] ?: "Lift",
                massKg = r.massKg, bestMeanVelocityMs = r.bestMcv, velocityLoss = r.velocityLoss,
                setType = r.setType?.let { t -> com.saiyanstrong.domain.model.SetType.entries.firstOrNull { it.name == t } }
            )
        }
    }

    override suspend fun getSavedVideoReps(): List<SavedVideoRep> {
        val names = exerciseDao.getAll().first().associate { it.id to it.name }
        return barPathMetricsDao.getSavedReps().map { r ->
            SavedVideoRep(
                createdAtMs = r.createdAtMs, analysisId = r.analysisId, setLogId = r.setLogId, exerciseName = names[r.exerciseId].orEmpty(),
                meanVelocityMs = r.meanVelocityMs, peakVelocityMs = r.peakVelocityMs, romCm = r.romCm, confidence = r.confidence
            )
        }
    }

    override suspend fun deleteVideoAnalysis(id: Long) {
        appDatabase.withTransaction {
            barPathMetricsDao.deleteForAnalysis(id)
            videoAnalysisDao.deleteById(id)
        }
    }

    override suspend fun pruneAndListMediaPaths(staleBeforeMs: Long): Set<String> =
        appDatabase.withTransaction {
            videoAnalysisDao.deleteUnlinkedWorkoutAnalyses(staleBeforeMs)
            barPathMetricsDao.deleteOrphanedReps()
            videoAnalysisDao.getAllMediaPaths().toSet()
        }

    private fun AnalysisSummaryRow.toSummary() = VideoAnalysisSummary(
        id, setLogId, thumbnailPath, isPr,
        confidence = ConfidenceLevel.entries.firstOrNull { it.name == confidence }, massKg = massKg, meanPowerWatts = meanPowerWatts
    )

    override fun getBarPathMetrics(setLogId: Long): Flow<BarPathAnalysis?> =
        barPathMetricsDao.getForSetLog(setLogId).map { entity -> entity?.toDomain() }

    override fun getBarPathMetricsForSets(setLogIds: List<Long>): Flow<Map<Long, BarPathAnalysis>> {
        if (setLogIds.isEmpty()) return flowOf(emptyMap())
        return barPathMetricsDao.getForSetLogIds(setLogIds).map { entities ->
            entities.associate { it.setLogId!! to it.toDomain() }
        }
    }

    override suspend fun deleteBarPathMetrics(setLogId: Long) {
        barPathMetricsDao.deleteForSetLog(setLogId)
    }

    override fun getFreestandingAnalysesForExercise(exerciseId: Int): Flow<List<TimestampedBarPathAnalysis>> =
        barPathMetricsDao.getFreestandingForExercise(exerciseId).map { entities ->
            entities.map { TimestampedBarPathAnalysis(it.createdAtMs, it.toDomain()) }
        }

    override fun getFreestandingCountThisMonth(): Flow<Int> {
        val monthStartMs = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return videoAnalysisDao.countGallerySince(monthStartMs)
    }

    private fun BarPathAnalysis.toEntity(setLogId: Long?, exerciseId: Int, createdAtMs: Long, analysisId: Long) =
        BarPathMetricsEntity(
            setLogId = setLogId,
            exerciseId = exerciseId,
            createdAtMs = createdAtMs,
            peakVelocityMs = peakVelocityMs,
            meanConcentricVelocityMs = meanConcentricVelocityMs,
            peakPowerWatts = peakPowerWatts,
            meanPowerWatts = meanPowerWatts,
            rangeOfMotionCm = rangeOfMotionCm,
            barPathDeviationCm = barPathDeviationCm,
            velocityZone = velocityZone.name,
            details = metrics?.toColumns(),
            analysisId = analysisId
        )

    private fun BarPathMetricsEntity.toDomain() = BarPathAnalysis(
        peakVelocityMs = peakVelocityMs,
        meanConcentricVelocityMs = meanConcentricVelocityMs,
        peakPowerWatts = peakPowerWatts,
        meanPowerWatts = meanPowerWatts,
        rangeOfMotionCm = rangeOfMotionCm,
        barPathDeviationCm = barPathDeviationCm,
        velocityZone = VelocityZone.valueOf(velocityZone),
        metrics = details?.toRepMetrics(rangeOfMotionCm, meanConcentricVelocityMs, peakVelocityMs)
    )
}
