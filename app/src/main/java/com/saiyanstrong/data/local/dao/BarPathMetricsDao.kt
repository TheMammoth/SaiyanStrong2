package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.saiyanstrong.data.local.entity.BarPathMetricsEntity
import kotlinx.coroutines.flow.Flow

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


    @Query("SELECT * FROM bar_path_metrics")
    fun getAll(): Flow<List<BarPathMetricsEntity>>

    @Query("UPDATE bar_path_metrics SET set_log_id = :setLogId WHERE analysis_id = :analysisId")
    suspend fun linkToSet(analysisId: Long, setLogId: Long)

    @Query("DELETE FROM bar_path_metrics WHERE analysis_id IS NOT NULL AND analysis_id NOT IN (SELECT id FROM video_analyses)")
    suspend fun deleteOrphanedReps()

    @Query("DELETE FROM bar_path_metrics WHERE analysis_id = :analysisId")
    suspend fun deleteForAnalysis(analysisId: Long)

    @Query("DELETE FROM bar_path_metrics WHERE set_log_id = :setLogId")
    suspend fun deleteForSetLog(setLogId: Long)

    @Query("DELETE FROM bar_path_metrics")
    suspend fun deleteAll()
}
