package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

/**
 * A running workout as it is kept on the phone until it's finished or thrown away. A new field needs a default, or an
 * update of the app can't read the file of the version before.
 */
@Serializable
data class WorkoutDraft(
    /** Also the date of the finished workout, so the workout can be found in the database again. */
    val startedMs: Long,
    /** Long breaks with the app closed; they don't count in the duration. */
    val pausedMs: Long = 0,
    /** The last change. */
    val savedMs: Long = 0,
    val templateId: Long? = null,
    val programDayId: Long? = null,
    val exercises: List<DraftExercise> = emptyList(),
    /** Exercise id → the style picked by hand. */
    val pickedStyles: Map<Int, Long?> = emptyMap(),
    val rest: DraftRest? = null
) {
    val setCount: Int get() = exercises.sumOf { it.sets.size }

    /** The videos of its sets. */
    val analysisIds: List<Long> get() = exercises.flatMap { exercise -> exercise.sets.mapNotNull { it.analysisId } }

    /** The workout goes on at [nowMs]: more than [LONG_BREAK_MS] without a change counts as a break. */
    fun resumedAt(nowMs: Long): WorkoutDraft {
        val breakMs = nowMs - savedMs
        return if (savedMs > 0 && breakMs > LONG_BREAK_MS) copy(pausedMs = pausedMs + breakMs) else this
    }

    companion object {
        const val LONG_BREAK_MS = 3L * 60 * 60 * 1000
    }
}

@Serializable
data class DraftExercise(
    val exerciseId: Int,
    val sets: List<SetLog> = emptyList(),
    val supersetGroup: Int? = null,
    /** Rows not ticked yet, the planned ones included. */
    val openRows: Int = 0,
    /** All sets of the plan, also the ones already done; null = no plan. */
    val targets: List<TemplateSet>? = null,
    /** The sets of the plan still to do; null = no plan. */
    val plannedRows: List<DraftPlannedRow>? = null,
    val templateNote: String? = null,
    /** Row → what the user typed or picked in it. */
    val typed: Map<String, RowInput> = emptyMap()
)

@Serializable
data class DraftPlannedRow(val key: Int, val target: TemplateSet, val weightKg: Double? = null, val maxKg: Double? = null)

/** What the user changed in a row that isn't ticked yet; null = as the row started. */
@Serializable
data class RowInput(
    val kg: String? = null,
    val reps: String? = null,
    val rpe: Float? = null,
    val isFailure: Boolean = false,
    val setType: SetType? = null
)

@Serializable
data class DraftRest(val exerciseId: Int, val endsMs: Long)
