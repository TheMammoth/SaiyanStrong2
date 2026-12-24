package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

/** A program of the library (`assets/programs/library.json`). Using it makes a copy the user can edit. */
@Serializable
data class BuiltInProgram(
    val key: String,
    val name: String,
    val level: String,
    /** What it's for, in one line. */
    val goal: String,
    val details: String,
    val weeks: Int,
    val daysPerWeek: Int,
    /** Lifts whose first kg the user types, with the kg suggested. */
    val startKg: List<BuiltInStartKg> = emptyList(),
    /** Main lifts whose max sets the kg. */
    val maxExerciseIds: List<Int> = emptyList(),
    val days: List<BuiltInDay>
)

@Serializable
data class BuiltInStartKg(val id: Int, val kg: Double)

/** The same workout on [day] of each of [weeks]. */
@Serializable
data class BuiltInDay(val weeks: List<Int>, val day: Int, val name: String, val exercises: List<BuiltInExercise>)

@Serializable
data class BuiltInExercise(
    val id: Int,
    val sets: List<BuiltInSets>,
    val note: String? = null,
    /** [TemplateExercise.progressionKg]. */
    val addKg: Double? = null
)

/** [count] equal sets with at most one kind of load. */
@Serializable
data class BuiltInSets(
    val count: Int = 1,
    val reps: Int,
    val repsMax: Int? = null,
    val type: String = "WORK",
    val percent: Double? = null,
    val rpe: Double? = null,
    val topSetPercent: Double? = null,
    /** The kg the user typed for the exercise. */
    val startKg: Boolean = false
)

/** A day before it's saved as part of a program. */
data class PlannedDay(val position: ProgramPosition, val name: String, val exercises: List<TemplateExercise>)
