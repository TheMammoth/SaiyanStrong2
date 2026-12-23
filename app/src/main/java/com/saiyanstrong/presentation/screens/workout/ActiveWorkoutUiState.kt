package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.weightStepKg
import com.saiyanstrong.domain.util.Supersets

internal const val REST_DURATION_SECONDS = 90

data class ActiveWorkoutUiState(
    val exerciseLogs: List<ExerciseLog> = emptyList(),
    val availableExercises: List<Exercise> = emptyList(),
    val exerciseUsage: Map<Int, ExerciseUsage> = emptyMap(),
    val previousPerformance: Map<Int, List<SetLog>> = emptyMap(),
    val pendingSetCounts: Map<Int, Int> = emptyMap(),  // exerciseId → visible pending row count
    /** Exercise id → its rows from the template still to do; they come before the other pending rows and are part of the count. */
    val plannedSets: Map<Int, List<PlannedSet>> = emptyMap(),
    /** Exercise id → its note in the template. */
    val templateNotes: Map<Int, String> = emptyMap(),
    /** Exercise id → the user's own note, for every exercise that has one. */
    val exerciseNotes: Map<Int, String> = emptyMap(),
    val restTimerForExerciseId: Int? = null,
    val restTimerSecondsRemaining: Int? = null,
    val restTimerTotalSeconds: Int = REST_DURATION_SECONDS,
    val isExercisePickerVisible: Boolean = false,
    /** The exercise the picker replaces; null = it adds one. */
    val replacingExerciseId: Int? = null,
    val completedSessionId: Long? = null,
    /** The last swiped-away set, kept until the Undo bar goes away. */
    val deletedSet: DeletedSet? = null,
    /** Exercise id → the style the user picked by hand; the lift's next sets in this workout get it too. */
    val pickedStyles: Map<Int, Long?> = emptyMap()
)

/** A set removed by swipe, so Undo can put it back where it was. */
data class DeletedSet(val exerciseId: Int, val index: Int, val set: SetLog)

internal val workoutSupersets = Supersets<ExerciseLog>({ it.supersetGroup }, { log, group -> log.copy(supersetGroup = group) })

/** Changes the order or the supersets; [change] gets the exercises and the place of [exerciseId]. */
internal fun ActiveWorkoutUiState.withOrder(exerciseId: Int, change: (List<ExerciseLog>, Int) -> List<ExerciseLog>): ActiveWorkoutUiState {
    val index = exerciseLogs.indexOfFirst { it.exercise.id == exerciseId }
    return if (index < 0) this else copy(exerciseLogs = change(exerciseLogs, index).numbered())
}

internal fun List<ExerciseLog>.numbered(): List<ExerciseLog> = mapIndexed { index, log -> log.copy(orderIndex = index) }

/**
 * Puts [exercise] in the place of one without logged sets, with its rows and superset. Planned reps, types and rest stay, % and RPE
 * use [maxKg] of the new exercise; a fixed kg is dropped, it says nothing about another exercise.
 */
internal fun ActiveWorkoutUiState.withReplaced(
    exerciseId: Int, exercise: Exercise, maxKg: Double?, previousSets: List<SetLog>
): ActiveWorkoutUiState {
    val old = exerciseLogs.firstOrNull { it.exercise.id == exerciseId } ?: return this
    if (old.sets.isNotEmpty() || exerciseLogs.any { it.exercise.id == exercise.id }) return this
    val targets = plannedSets[exerciseId]?.map {
        if (it.target.loadMode == TargetLoad.KG) it.target.copy(loadMode = TargetLoad.NONE, targetKg = null) else it.target
    }
    return copy(
        exerciseLogs = exerciseLogs.map { if (it.exercise.id == exerciseId) it.copy(exercise = exercise) else it },
        pendingSetCounts = pendingSetCounts - exerciseId + (exercise.id to (pendingSetCounts[exerciseId] ?: 1)),
        plannedSets = (plannedSets - exerciseId).let {
            if (targets == null) it else it + (exercise.id to planSets(targets, maxKg, exercise.weightStepKg))
        },
        templateNotes = templateNotes - exerciseId,
        previousPerformance = previousPerformance - exerciseId + (exercise.id to previousSets)
    )
}

/**
 * Does the rest start after the set just logged for [exerciseId]? In a superset only when no exercise below it still has its set of
 * this round to do. A plan says how many sets those have; without one they always come next.
 */
internal fun ActiveWorkoutUiState.startsRestAfter(exerciseId: Int): Boolean {
    val index = exerciseLogs.indexOfFirst { it.exercise.id == exerciseId }
    if (index < 0) return true
    val setsDone = exerciseLogs[index].sets.size
    return workoutSupersets.membersOf(exerciseLogs, index)
        .dropWhile { it.exercise.id != exerciseId }.drop(1)
        .none { log ->
            val id = log.exercise.id
            log.sets.size < setsDone && ((pendingSetCounts[id] ?: 0) > 0 || id !in plannedSets)
        }
}

internal fun Map<Int, List<PlannedSet>>.afterTopSet(state: ActiveWorkoutUiState, exerciseId: Int, topSetKg: Double): Map<Int, List<PlannedSet>> {
    val rows = this[exerciseId] ?: return this
    val exercise = state.exerciseLogs.firstOrNull { it.exercise.id == exerciseId }?.exercise ?: return this
    return this + (exerciseId to rows.afterTopSet(topSetKg, exercise.weightStepKg))
}

internal fun Map<Int, List<PlannedSet>>.without(exerciseId: Int, plannedKey: Int?): Map<Int, List<PlannedSet>> =
    if (plannedKey == null) this else this + (exerciseId to this[exerciseId].orEmpty().filterNot { it.key == plannedKey })
