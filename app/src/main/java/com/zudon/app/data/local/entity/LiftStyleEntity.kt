package com.zudon.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A style of a lift (DB v20). Enum columns hold the names of [com.zudon.app.domain.model.LiftStyle]'s enums. */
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
    @ColumnInfo(name = "knee_travel_cm") val kneeTravelCm: Double? = null,
    @ColumnInfo(name = "stance_width_cm") val stanceWidthCm: Double? = null
) {
    companion object {
        /** Not 41: an own style made before the grips of the pull-ups came can have that number. */
        const val PRESS_NORMAL_ID = 401L

        /** Competition and Gym for squat, deadlift and bench, Normal for the overhead press, grips for pull-ups, chin-ups and dips. Fixed ids, inserted with IGNORE on every start,
         * so a removed (archived) or renamed one never comes back by itself. */
        val DEFAULTS: List<LiftStyleEntity> = listOf(1, 2, 3).flatMap { exerciseId ->
            listOf(
                LiftStyleEntity(
                    id = exerciseId * 10L + 1, exerciseId = exerciseId, name = "Competition", role = "COMPETITION",
                    repStop = if (exerciseId == 1) null else "STOPPED"
                ),
                LiftStyleEntity(id = exerciseId * 10L + 2, exerciseId = exerciseId, name = "Gym", role = "GYM")
            )
        } + LiftStyleEntity(id = PRESS_NORMAL_ID, exerciseId = 4, name = "Normal", role = "GYM") + grips(72, normalCm = 60.0, narrowCm = 35.0, wideCm = 85.0) + grips(73, normalCm = 40.0, narrowCm = 25.0, wideCm = 60.0) +
            grips(52, normalCm = 50.0, narrowCm = null, wideCm = 65.0) + grips(68, normalCm = 50.0, narrowCm = null, wideCm = 65.0)

        private fun grips(exerciseId: Int, normalCm: Double, narrowCm: Double?, wideCm: Double) = listOfNotNull(
            LiftStyleEntity(id = exerciseId * 10L + 1, exerciseId = exerciseId, name = "Normal", role = "GYM", gripWidthCm = normalCm),
            narrowCm?.let { LiftStyleEntity(id = exerciseId * 10L + 2, exerciseId = exerciseId, name = "Narrow", role = "CUSTOM", gripWidthCm = it) },
            LiftStyleEntity(id = exerciseId * 10L + 3, exerciseId = exerciseId, name = "Wide", role = "CUSTOM", gripWidthCm = wideCm)
        )
    }
}
