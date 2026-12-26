package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.BarPathMetricsEntity
import kotlinx.coroutines.flow.Flow

data class SavedRepRow(
    val createdAtMs: Long, val analysisId: Long?, val setLogId: Long?, val exerciseId: Int,
    val meanVelocityMs: Double, val peakVelocityMs: Double, val romCm: Double, val confidence: String?
)

@Dao
interface BarPathMetricsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(metrics: List<BarPathMetricsEntity>)

    @Query("SELECT * FROM bar_path_metrics WHERE set_log_id = :setLogId")
    fun getForSetLog(setLogId: Long): Flow<BarPathMetricsEntity?>

    @Query("SELECT * FROM bar_path_metrics WHERE set_log_id IN (:setLogIds)")
    fun getForSetLogIds(setLogIds: List<Long>): Flow<List<BarPathMetricsEntity>>

    // Freestanding = no set: pre-v12 rows, and gallery analyses saved before they got their own set.
    // Excludes workout analyses still waiting for their workout to be saved.
    @Query(
        "SELECT * FROM bar_path_metrics WHERE exercise_id = :exerciseId AND set_log_id IS NULL AND " +
            "(analysis_id IS NULL OR analysis_id IN (SELECT id FROM video_analyses WHERE is_gallery = 1)) " +
            "ORDER BY created_at_ms DESC"
    )
    fun getFreestandingForExercise(exerciseId: Int): Flow<List<BarPathMetricsEntity>>


    /** Without workout analyses still waiting for their set; the series aren't read. */
    @Query(
        "SELECT m.created_at_ms AS createdAtMs, m.analysis_id AS analysisId, m.set_log_id AS setLogId, m.exercise_id AS exerciseId, " +
            "m.mean_concentric_velocity_ms AS meanVelocityMs, m.peak_velocity_ms AS peakVelocityMs, " +
            "m.range_of_motion_cm AS romCm, va.confidence_level AS confidence " +
            "FROM bar_path_metrics m LEFT JOIN video_analyses va ON va.id = m.analysis_id " +
            "WHERE m.set_log_id IS NOT NULL OR m.analysis_id IS NULL OR va.is_gallery = 1"
    )
    suspend fun getSavedReps(): List<SavedRepRow>

    @Query("SELECT * FROM bar_path_metrics WHERE analysis_id = :analysisId ORDER BY mean_concentric_velocity_ms DESC LIMIT 1")
    suspend fun getBestRep(analysisId: Long): BarPathMetricsEntity?

    @Query("SELECT * FROM bar_path_metrics")
    fun getAll(): Flow<List<BarPathMetricsEntity>>

    @Query("UPDATE bar_path_metrics SET set_log_id = :setLogId WHERE analysis_id = :analysisId")
    suspend fun linkToSet(analysisId: Long, setLogId: Long)

    @Query("DELETE FROM bar_path_metrics WHERE analysis_id IS NOT NULL AND analysis_id NOT IN (SELECT id FROM video_analyses)")
    suspend fun deleteOrphanedReps()

    @Query("UPDATE bar_path_metrics SET exercise_id = :exerciseId WHERE analysis_id = :analysisId")
    suspend fun changeExercise(analysisId: Long, exerciseId: Int)

    @Query("UPDATE bar_path_metrics SET exercise_id = :exerciseId WHERE set_log_id = :setLogId")
    suspend fun changeExerciseOfSet(setLogId: Long, exerciseId: Int)

    @Query("DELETE FROM bar_path_metrics WHERE analysis_id = :analysisId")
    suspend fun deleteForAnalysis(analysisId: Long)

    @Query("DELETE FROM bar_path_metrics WHERE set_log_id = :setLogId")
    suspend fun deleteForSetLog(setLogId: Long)

    @Query("DELETE FROM bar_path_metrics")
    suspend fun deleteAll()
}
