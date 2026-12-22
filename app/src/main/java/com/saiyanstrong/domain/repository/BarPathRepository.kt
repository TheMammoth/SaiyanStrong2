package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.util.MeasurementConfidence
import kotlinx.coroutines.flow.Flow

interface BarPathRepository {
    /**
     * Saves one analysed video and its reps. [setLogId] null = not linked to a logged set. A set keeps
     * only its latest analysis (an older one and its reps are replaced). [trimStartUs]/[trimEndUs] =
     * the part of the video that was analysed.
     */
    suspend fun saveVideoAnalysis(
        setLogId: Long?,
        exerciseId: Int,
        trimStartUs: Long,
        trimEndUs: Long,
        reps: List<BarPathAnalysis>,
        confidence: MeasurementConfidence? = null
    )
    fun getBarPathMetrics(setLogId: Long): Flow<BarPathAnalysis?>
    fun getBarPathMetricsForSets(setLogIds: List<Long>): Flow<Map<Long, BarPathAnalysis>>
    suspend fun deleteBarPathMetrics(setLogId: Long)

    fun getFreestandingAnalysesForExercise(exerciseId: Int): Flow<List<TimestampedBarPathAnalysis>>
    fun getFreestandingCountThisMonth(): Flow<Int>
}

/** A freestanding analysis has no set to hang a date off of, so it carries its own timestamp. */
data class TimestampedBarPathAnalysis(val createdAtMs: Long, val analysis: BarPathAnalysis)
