package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(
    tableName = "bar_path_metrics",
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
    indices = [Index("set_log_id"), Index("exercise_id"), Index("created_at_ms"), Index("analysis_id")]
)
data class BarPathMetricsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "set_log_id") val setLogId: Long?,
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "peak_velocity_ms") val peakVelocityMs: Double,
    @ColumnInfo(name = "mean_concentric_velocity_ms") val meanConcentricVelocityMs: Double,
    @ColumnInfo(name = "peak_power_watts") val peakPowerWatts: Double,
    @ColumnInfo(name = "mean_power_watts") val meanPowerWatts: Double,
    @ColumnInfo(name = "range_of_motion_cm") val rangeOfMotionCm: Double,
    @ColumnInfo(name = "bar_path_deviation_cm") val barPathDeviationCm: Double,
    @ColumnInfo(name = "velocity_zone") val velocityZone: String,
    /** Per-rep detail + time series from the offline video pipeline (v10); null for older rows. */
    @Embedded val details: RepDetailColumns? = null,
    /** The video analysis this rep belongs to (DB v12); null for rows saved before v12. */
    @ColumnInfo(name = "analysis_id") val analysisId: Long? = null
)

/**
 * Detailed rep metrics (DB v10). [seriesJson] is the rep's full time series (t ms, height m,
 * velocity m/s, x m) as compact JSON, so charts can be redrawn later. Also the backup shape.
 */
@Serializable
data class RepDetailColumns(
    @ColumnInfo(name = "series_json") val seriesJson: String? = null,
    @ColumnInfo(name = "lift_off_ms") val liftOffMs: Long? = null,
    @ColumnInfo(name = "concentric_end_ms") val concentricEndMs: Long? = null,
    @ColumnInfo(name = "full_lockout_cm") val fullLockoutCm: Double? = null,
    @ColumnInfo(name = "peak_velocity_height_cm") val peakVelocityHeightCm: Double? = null,
    @ColumnInfo(name = "sticking_velocity_ms") val stickingVelocityMs: Double? = null,
    @ColumnInfo(name = "sticking_height_cm") val stickingHeightCm: Double? = null,
    @ColumnInfo(name = "second_peak_velocity_ms") val secondPeakVelocityMs: Double? = null,
    @ColumnInfo(name = "second_peak_height_cm") val secondPeakHeightCm: Double? = null,
    @ColumnInfo(name = "drift_min_cm") val driftMinCm: Double? = null,
    @ColumnInfo(name = "drift_max_cm") val driftMaxCm: Double? = null,
    @ColumnInfo(name = "eccentric_duration_ms") val eccentricDurationMs: Long? = null,
    @ColumnInfo(name = "peak_eccentric_velocity_ms") val peakEccentricVelocityMs: Double? = null,
    @ColumnInfo(name = "eccentric_start_ms") val eccentricStartMs: Long? = null,
)
