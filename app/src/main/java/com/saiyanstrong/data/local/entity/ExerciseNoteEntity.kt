package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** The user's own note on an exercise, shown in every workout (DB v24). */
@Entity(tableName = "exercise_notes")
data class ExerciseNoteEntity(
    @PrimaryKey @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    val note: String,
    @ColumnInfo(name = "updated_ms") val updatedMs: Long
)
