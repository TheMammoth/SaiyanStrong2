package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A style of a competition lift (DB v20). Enum columns hold the names of [com.saiyanstrong.domain.model.LiftStyle]'s enums. */
@Entity(tableName = "lift_styles", indices = [Index("exercise_id")])
data class LiftStyleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    val name: String,
    val role: String,
    @ColumnInfo(name = "bar_position") val barPosition: String? = null,
    @ColumnInfo(name = "squat_hip_cm") val squatHipCm: Double? = null,
    val arch: String? = null,
    @ColumnInfo(name = "grip_width_cm") val gripWidthCm: Double? = null,
    val stance: String? = null,
    @ColumnInfo(name = "rep_stop") val repStop: String? = null,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    @ColumnInfo(name = "knee_travel_cm") val kneeTravelCm: Double? = null
) {
    companion object {
        /** Competition and Gym for squat, deadlift and bench. Fixed ids, inserted with IGNORE on every start,
         * so a removed (archived) or renamed one never comes back by itself. */
        val DEFAULTS: List<LiftStyleEntity> = listOf(1, 2, 3).flatMap { exerciseId ->
            listOf(
                LiftStyleEntity(
                    id = exerciseId * 10L + 1, exerciseId = exerciseId, name = "Competition", role = "COMPETITION",
                    repStop = if (exerciseId == 1) null else "STOPPED"
                ),
                LiftStyleEntity(id = exerciseId * 10L + 2, exerciseId = exerciseId, name = "Gym", role = "GYM")
            )
        }
    }
}
