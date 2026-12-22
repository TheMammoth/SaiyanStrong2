package com.saiyanstrong.data.repository

import androidx.room.withTransaction
import com.saiyanstrong.data.local.AppDatabase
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
import com.saiyanstrong.domain.util.MeasurementConfidence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BarPathRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val barPathMetricsDao: BarPathMetricsDao,
    private val videoAnalysisDao: VideoAnalysisDao
) : BarPathRepository {

    override suspend fun saveVideoAnalysis(
        setLogId: Long?,
        exerciseId: Int,
        trimStartUs: Long,
        trimEndUs: Long,
        reps: List<BarPathAnalysis>,
        confidence: MeasurementConfidence?
    ) {
        val now = System.currentTimeMillis()
        appDatabase.withTransaction {
            if (setLogId != null) {
                // One analysis per set: replace the old one (and its reps, incl. pre-v12 rows).
                barPathMetricsDao.deleteForSetLog(setLogId)
                videoAnalysisDao.deleteForSetLog(setLogId)
            }
            val analysisId = videoAnalysisDao.insert(
                VideoAnalysisEntity(
                    setLogId = setLogId, exerciseId = exerciseId, createdAtMs = now,
                    trimStartUs = trimStartUs, trimEndUs = trimEndUs,
                    confidenceLevel = confidence?.level?.name, camShiftPct = confidence?.camShiftPct,
                    rejectedFrac = confidence?.rejectedFrac, medianInliers = confidence?.medianInliers
                )
            )
            barPathMetricsDao.insertAll(reps.map { it.toEntity(setLogId, exerciseId, now, analysisId) })
        }
    }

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
        return barPathMetricsDao.countFreestandingSince(monthStartMs)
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
