package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One analysed video (DB v12). Its reps live in `bar_path_metrics` (`analysis_id`). A logged set has
 * at most one analysis (unique [setLogId]; SQLite allows several NULLs for unlinked analyses).
 * [trimStartUs]/[trimEndUs] = the range of the video that was analysed. [videoPath] stays null until
 * videos are kept with their analysis. The four confidence columns (v13) are null for analyses
 * saved before measurement confidence existed.
 */
@Entity(
    tableName = "video_analyses",
    foreignKeys = [
        ForeignKey(
            entity = SetLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["set_log_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"]
        )
    ],
    indices = [Index(value = ["set_log_id"], unique = true), Index("exercise_id")]
)
data class VideoAnalysisEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "set_log_id") val setLogId: Long?,
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "video_path") val videoPath: String? = null,
    @ColumnInfo(name = "trim_start_us") val trimStartUs: Long,
    @ColumnInfo(name = "trim_end_us") val trimEndUs: Long,
    /** GREEN / AMBER / RED ([com.saiyanstrong.domain.util.ConfidenceLevel]). */
    @ColumnInfo(name = "confidence_level") val confidenceLevel: String? = null,
    @ColumnInfo(name = "cam_shift_pct") val camShiftPct: Double? = null,
    @ColumnInfo(name = "rejected_frac") val rejectedFrac: Double? = null,
    @ColumnInfo(name = "median_inliers") val medianInliers: Int? = null
)
