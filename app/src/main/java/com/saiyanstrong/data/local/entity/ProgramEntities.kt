package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A training program (v25): [weeks] × [daysPerWeek] days, each in [ProgramDayEntity]. */
@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "created_ms") val createdMs: Long,
    /** The library program it was copied from. */
    @ColumnInfo(name = "built_in_key") val builtInKey: String? = null,
    val weeks: Int,
    @ColumnInfo(name = "days_per_week") val daysPerWeek: Int
)

/** One day of a program. Its name and exercises are those of its own template. */
@Entity(
    tableName = "program_days",
    foreignKeys = [
        ForeignKey(
            entity = ProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["program_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["template_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("program_id"), Index("template_id")]
)
data class ProgramDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "program_id") val programId: Long,
    /** 1-based, like [day]. */
    val week: Int,
    val day: Int,
    @ColumnInfo(name = "template_id") val templateId: Long
)

/** A program being done, or done to the end ([finishedMs]). A stopped run is deleted. */
@Entity(
    tableName = "program_runs",
    foreignKeys = [
        ForeignKey(
            entity = ProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["program_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("program_id")]
)
data class ProgramRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "program_id") val programId: Long,
    @ColumnInfo(name = "started_ms") val startedMs: Long,
    @ColumnInfo(name = "finished_ms") val finishedMs: Long? = null,
    @ColumnInfo(name = "current_week") val currentWeek: Int,
    @ColumnInfo(name = "current_day") val currentDay: Int
)

/** Kg added to an exercise's targets during one run, so a new run starts from the base again. */
@Entity(
    tableName = "program_run_loads",
    primaryKeys = ["run_id", "exercise_id"],
    foreignKeys = [
        ForeignKey(
            entity = ProgramRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["run_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ProgramRunLoadEntity(
    @ColumnInfo(name = "run_id") val runId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    @ColumnInfo(name = "added_kg") val addedKg: Double
)
