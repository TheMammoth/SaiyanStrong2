package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One planned set of a template exercise (v23). A template exercise without rows here has no targets. */
@Entity(
    tableName = "template_sets",
    foreignKeys = [
        ForeignKey(
            entity = TemplateExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["template_exercise_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("template_exercise_id")]
)
data class TemplateSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "template_exercise_id") val templateExerciseId: Long,
    @ColumnInfo(name = "set_number") val setNumber: Int,
    /** [com.saiyanstrong.domain.model.SetType] name. */
    @ColumnInfo(name = "set_type") val setType: String,
    @ColumnInfo(name = "reps_min") val repsMin: Int,
    @ColumnInfo(name = "reps_max") val repsMax: Int,
    @ColumnInfo(name = "is_amrap") val isAmrap: Boolean,
    /** [com.saiyanstrong.domain.model.TargetLoad] name. */
    @ColumnInfo(name = "load_mode") val loadMode: String,
    @ColumnInfo(name = "target_kg") val targetKg: Double? = null,
    @ColumnInfo(name = "target_percent") val targetPercent: Double? = null,
    @ColumnInfo(name = "target_rpe") val targetRpe: Float? = null,
    @ColumnInfo(name = "rest_sec") val restSec: Int? = null
)
