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
    @ColumnInfo(name = "median_inliers") val medianInliers: Int? = null,
    // v14: what's needed to reopen the result (the clip keeps only the trimmed part of the video).
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String? = null,
    @ColumnInfo(name = "track_path") val trackPath: String? = null,
    /** Original-video time (µs) of the saved clip's t = 0. */
    @ColumnInfo(name = "video_start_us") val videoStartUs: Long? = null,
    @ColumnInfo(name = "meters_per_pixel") val metersPerPixel: Double? = null,
    @ColumnInfo(name = "mass_kg") val massKg: Double? = null,
    @ColumnInfo(name = "is_pr", defaultValue = "0") val isPr: Boolean = false,
    /** Started from the gallery/Home card (counts towards the free monthly quota). An analysis with
     * no set and not from the gallery is waiting for its workout to be saved. */
    @ColumnInfo(name = "is_gallery", defaultValue = "0") val isGallery: Boolean = false,
    // v15: speed loss over the set (0..1, sets with 2+ reps) and rep 1's mean velocity ("vs last time").
    @ColumnInfo(name = "velocity_loss") val velocityLoss: Double? = null,
    @ColumnInfo(name = "rep1_mean_velocity_ms") val rep1MeanVelocityMs: Double? = null
)
