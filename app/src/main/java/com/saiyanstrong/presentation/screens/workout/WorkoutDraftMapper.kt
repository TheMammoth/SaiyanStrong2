package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.DraftExercise
import com.saiyanstrong.domain.model.DraftPlannedRow
import com.saiyanstrong.domain.model.DraftRest
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.WorkoutDraft

/** What stays the same while a workout runs. */
data class WorkoutStart(
    val startedMs: Long,
    val pausedMs: Long = 0,
    /** null = not from a template. */
    val templateId: Long? = null,
    /** Set when the workout was started from a program. */
    val programDayId: Long? = null
) {
    fun durationMs(nowMs: Long): Long = nowMs - startedMs - pausedMs
}

internal val WorkoutDraft.start: WorkoutStart get() = WorkoutStart(startedMs, pausedMs, templateId, programDayId)

internal fun ActiveWorkoutUiState.toDraft(start: WorkoutStart, typed: Map<RowId, RowInput>): WorkoutDraft = WorkoutDraft(
    startedMs = start.startedMs, pausedMs = start.pausedMs, templateId = start.templateId, programDayId = start.programDayId,
    exercises = exerciseLogs.map { log ->
        val id = log.exercise.id
        DraftExercise(
            exerciseId = id, sets = log.sets, supersetGroup = log.supersetGroup, openRows = pendingSetCounts[id] ?: 0,
            targets = targets[id],
            plannedRows = plannedSets[id]?.map { DraftPlannedRow(it.key, it.target, it.weightKg, it.maxKg) },
            templateNote = templateNotes[id],
            typed = typed.filterKeys { it.exerciseId == id }.mapKeys { it.key.key }
        )
    },
    pickedStyles = pickedStyles,
    rest = restEndsMs?.let { endsMs -> restTimerForExerciseId?.let { DraftRest(it, endsMs) } }
)

/** The saved workout on the screen again. [exercises] has all of its exercises. The rest is started by the caller. */
internal fun ActiveWorkoutUiState.withDraft(
    draft: WorkoutDraft, exercises: Map<Int, Exercise>, previousSets: Map<Int, List<SetLog>>
): ActiveWorkoutUiState = copy(
    exerciseLogs = draft.exercises.mapIndexed { index, saved ->
        ExerciseLog(exercise = exercises.getValue(saved.exerciseId), sets = saved.sets, orderIndex = index, supersetGroup = saved.supersetGroup)
    },
    previousPerformance = previousSets,
    pendingSetCounts = draft.exercises.associate { it.exerciseId to it.openRows },
    plannedSets = draft.valuesOf { saved -> saved.plannedRows?.map { PlannedSet(it.key, it.target, it.weightKg, it.maxKg) } },
    targets = draft.valuesOf { it.targets },
    templateNotes = draft.valuesOf { it.templateNote },
    pickedStyles = draft.pickedStyles
)

internal fun WorkoutDraft.typedRows(): Map<RowId, RowInput> =
    exercises.flatMap { saved -> saved.typed.map { (key, input) -> RowId(saved.exerciseId, key) to input } }.toMap()

private fun <T : Any> WorkoutDraft.valuesOf(value: (DraftExercise) -> T?): Map<Int, T> =
    exercises.mapNotNull { saved -> value(saved)?.let { saved.exerciseId to it } }.toMap()
