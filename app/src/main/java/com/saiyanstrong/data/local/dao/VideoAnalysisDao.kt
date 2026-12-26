package com.saiyanstrong.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.saiyanstrong.data.local.entity.VideoAnalysisEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoAnalysisDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(analysis: VideoAnalysisEntity): Long

    @Update
    suspend fun update(analysis: VideoAnalysisEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(analyses: List<VideoAnalysisEntity>)

    @Query("SELECT * FROM video_analyses WHERE set_log_id = :setLogId")
    suspend fun getForSetLog(setLogId: Long): VideoAnalysisEntity?

    @Query("SELECT * FROM video_analyses")
    fun getAll(): Flow<List<VideoAnalysisEntity>>

    @Query("SELECT * FROM video_analyses WHERE id = :id")
    suspend fun getById(id: Long): VideoAnalysisEntity?

    @Query(SUMMARY + "FROM video_analyses va WHERE va.set_log_id IN (:setLogIds)")
    fun getSummariesForSets(setLogIds: List<Long>): Flow<List<AnalysisSummaryRow>>

    @Query(SUMMARY + "FROM video_analyses va WHERE va.id IN (:ids)")
    fun getSummaries(ids: List<Long>): Flow<List<AnalysisSummaryRow>>

    @Query("UPDATE video_analyses SET set_log_id = :setLogId WHERE id = :id")
    suspend fun linkToSet(id: Long, setLogId: Long)

    @Query("UPDATE video_analyses SET exercise_id = :exerciseId WHERE id = :id")
    suspend fun changeExercise(id: Long, exerciseId: Int)

    @Query("UPDATE video_analyses SET exercise_id = :exerciseId WHERE set_log_id = :setLogId")
    suspend fun changeExerciseOfSet(setLogId: Long, exerciseId: Int)

    @Query("DELETE FROM video_analyses WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Workout analyses whose workout was never saved (no set, not from the gallery). */
    @Query("DELETE FROM video_analyses WHERE set_log_id IS NULL AND is_gallery = 0 AND created_at_ms < :beforeMs")
    suspend fun deleteUnlinkedWorkoutAnalyses(beforeMs: Long)

    @Query("SELECT video_path FROM video_analyses WHERE video_path IS NOT NULL UNION SELECT thumbnail_path FROM video_analyses WHERE thumbnail_path IS NOT NULL UNION SELECT track_path FROM video_analyses WHERE track_path IS NOT NULL")
    suspend fun getAllMediaPaths(): List<String>

    @Query(
        "SELECT (SELECT COUNT(*) FROM video_analyses WHERE is_gallery = 1 AND created_at_ms >= :monthStartMs) + " +
            "(SELECT COUNT(*) FROM bar_path_metrics WHERE set_log_id IS NULL AND analysis_id IS NULL AND created_at_ms >= :monthStartMs)"
    )
    fun countGallerySince(monthStartMs: Long): Flow<Int>

    @Query("DELETE FROM video_analyses WHERE set_log_id = :setLogId")
    suspend fun deleteForSetLog(setLogId: Long)

    @Query("DELETE FROM video_analyses")
    suspend fun deleteAll()

    /** Saved analyses of [exerciseId] that can be reopened (clip + track kept), newest first, with
     * the stored rep's mean velocity. */
    @Query(
        "SELECT va.id AS id, va.created_at_ms AS createdAtMs, va.mass_kg AS massKg, va.video_path AS videoPath, va.track_path AS trackPath, " +
            "(SELECT MAX(m.mean_concentric_velocity_ms) FROM bar_path_metrics m WHERE m.analysis_id = va.id) AS meanVelocityMs " +
            "FROM video_analyses va WHERE va.exercise_id = :exerciseId AND va.video_path IS NOT NULL " +
            "AND va.track_path IS NOT NULL AND va.meters_per_pixel IS NOT NULL ORDER BY va.created_at_ms DESC"
    )
    fun getDuoCandidates(exerciseId: Int): Flow<List<DuoCandidateRow>>

    /** Load-velocity points of [exerciseId] since [sinceMs]: weight + the stored (fastest) rep's mean
     * velocity, Measured/Estimated analyses with a weight only. */
    @Query(
        "SELECT va.mass_kg AS loadKg, MAX(m.mean_concentric_velocity_ms) AS velocityMs, s.style_id AS styleId, " +
            "(va.set_log_id IS NULL AND va.is_gallery = 0) AS pending FROM video_analyses va " +
            "JOIN bar_path_metrics m ON m.analysis_id = va.id LEFT JOIN set_logs s ON s.id = va.set_log_id WHERE va.exercise_id = :exerciseId " +
            "AND va.created_at_ms >= :sinceMs AND va.confidence_level IN ('GREEN', 'AMBER') AND va.mass_kg > 0 " +
            "GROUP BY va.id"
    )
    suspend fun getLoadVelocityRows(exerciseId: Int, sinceMs: Long): List<LoadVelocityRow>

    /** Measured/Estimated analyses of [exerciseId] at [minKg] or more since [sinceMs], newest first, with the
     * sticking point of the stored (fastest) rep. */
    @Query(
        "SELECT COALESCE(va.mass_kg, s.weight_kg) AS massKg, va.track_path AS trackPath, va.meters_per_pixel AS metersPerPixel, " +
            "m.sticking_height_cm AS stickingCm, MAX(m.range_of_motion_cm) AS romCm, s.style_id AS styleId, " +
            "(va.set_log_id IS NULL AND va.is_gallery = 0) AS pending FROM video_analyses va " +
            "JOIN bar_path_metrics m ON m.analysis_id = va.id LEFT JOIN set_logs s ON s.id = va.set_log_id WHERE va.exercise_id = :exerciseId " +
            "AND va.created_at_ms >= :sinceMs AND va.confidence_level IN ('GREEN', 'AMBER') " +
            "AND COALESCE(va.mass_kg, s.weight_kg) >= :minKg AND m.range_of_motion_cm > 0 " +
            "GROUP BY va.id ORDER BY va.created_at_ms DESC"
    )
    suspend fun getHeavyRows(exerciseId: Int, sinceMs: Long, minKg: Double): List<HeavyAnalysisRow>

    /** ROM (cm) of every Measured/Estimated analysis with the style of its set, newest first (workout
     * analyses still waiting for their set left out). */
    @Query(
        "SELECT va.exercise_id AS exerciseId, s.style_id AS styleId, va.created_at_ms AS createdAtMs, " +
            "MAX(m.range_of_motion_cm) AS romCm FROM video_analyses va " +
            "JOIN bar_path_metrics m ON m.analysis_id = va.id LEFT JOIN set_logs s ON s.id = va.set_log_id WHERE va.confidence_level IN ('GREEN', 'AMBER') " +
            "AND (va.set_log_id IS NOT NULL OR va.is_gallery = 1) AND m.range_of_motion_cm > 0 " +
            "GROUP BY va.id ORDER BY va.created_at_ms DESC"
    )
    fun getAllRomRows(): Flow<List<ExerciseRomRow>>

    /** Every kept analysis for the recaps (workout analyses still waiting for their set left out). */
    @Query(
        "SELECT va.created_at_ms AS createdAtMs, va.exercise_id AS exerciseId, va.mass_kg AS massKg, " +
            "va.velocity_loss AS velocityLoss, s.set_type AS setType, " +
            "(SELECT MAX(m.mean_concentric_velocity_ms) FROM bar_path_metrics m WHERE m.analysis_id = va.id) AS bestMcv " +
            "FROM video_analyses va LEFT JOIN set_logs s ON s.id = va.set_log_id " +
            "WHERE va.set_log_id IS NOT NULL OR va.is_gallery = 1"
    )
    suspend fun getRecapRows(): List<RecapAnalysisRow>

    /** Mean velocities of analysed singles of [exerciseId] logged at RPE 10 ("Learn my MVT"). */
    @Query(
        "SELECT MAX(m.mean_concentric_velocity_ms) AS velocityMs, s.style_id AS styleId FROM video_analyses va " +
            "JOIN bar_path_metrics m ON m.analysis_id = va.id JOIN set_logs s ON s.id = va.set_log_id " +
            "WHERE va.exercise_id = :exerciseId AND s.reps = 1 AND s.rpe >= 10 GROUP BY va.id"
    )
    suspend fun getRpe10SingleVelocities(exerciseId: Int): List<SingleVelocityRow>

    /** Analyses of [exerciseId], newest first, before [beforeMs] with a weight in [minKg]..[maxKg] and a
     * stored rep-1 speed ("vs last time"). */
    @Query(
        "SELECT va.rep1_mean_velocity_ms AS rep1MeanVelocityMs, va.created_at_ms AS createdAtMs, s.style_id AS styleId, " +
            "(va.set_log_id IS NULL AND va.is_gallery = 0) AS pending FROM video_analyses va " +
            "LEFT JOIN set_logs s ON s.id = va.set_log_id WHERE va.exercise_id = :exerciseId AND va.id != :excludeId " +
            "AND va.rep1_mean_velocity_ms IS NOT NULL AND va.mass_kg BETWEEN :minKg AND :maxKg " +
            "AND va.created_at_ms < :beforeMs ORDER BY va.created_at_ms DESC"
    )
    suspend fun getPreviousSameWeight(exerciseId: Int, minKg: Double, maxKg: Double, excludeId: Long, beforeMs: Long): List<PreviousSpeedRow>
}

/** What set rows show of an analysis, with the power of its stored (fastest) rep. */
private const val SUMMARY =
    "SELECT va.id AS id, va.set_log_id AS setLogId, va.thumbnail_path AS thumbnailPath, va.is_pr AS isPr, " +
        "va.confidence_level AS confidence, va.mass_kg AS massKg, " +
        "(SELECT MAX(m.mean_power_watts) FROM bar_path_metrics m WHERE m.analysis_id = va.id) AS meanPowerWatts "

data class AnalysisSummaryRow(
    val id: Long, val setLogId: Long?, val thumbnailPath: String?, val isPr: Boolean,
    val confidence: String?, val massKg: Double?, val meanPowerWatts: Double?,
)

data class DuoCandidateRow(
    val id: Long, val createdAtMs: Long, val massKg: Double?, val videoPath: String, val trackPath: String, val meanVelocityMs: Double?,
)

data class ExerciseRomRow(val exerciseId: Int, val styleId: Long?, val createdAtMs: Long, val romCm: Double)

/** [pending] = recorded in a workout that isn't finished, so its set (and style) isn't known yet. */
data class LoadVelocityRow(val loadKg: Double, val velocityMs: Double, val styleId: Long?, val pending: Boolean)

data class HeavyAnalysisRow(
    val massKg: Double, val trackPath: String?, val metersPerPixel: Double?, val stickingCm: Double?, val romCm: Double,
    val styleId: Long?, val pending: Boolean,
)

data class SingleVelocityRow(val velocityMs: Double, val styleId: Long?)

data class PreviousSpeedRow(val rep1MeanVelocityMs: Double, val createdAtMs: Long, val styleId: Long?, val pending: Boolean)

data class RecapAnalysisRow(
    val createdAtMs: Long, val exerciseId: Int, val massKg: Double?, val velocityLoss: Double?,
    val setType: String?, val bestMcv: Double?,
)
