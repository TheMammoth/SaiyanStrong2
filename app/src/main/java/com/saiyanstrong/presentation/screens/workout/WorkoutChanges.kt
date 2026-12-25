package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.weightStepKg

// What a tap changes in the workout. Pure, so it can be tested without a screen.

internal fun ActiveWorkoutUiState.logOf(exerciseId: Int): ExerciseLog? = exerciseLogs.firstOrNull { it.exercise.id == exerciseId }

internal fun ActiveWorkoutUiState.withSets(exerciseId: Int, change: (List<SetLog>) -> List<SetLog>): ActiveWorkoutUiState = copy(
    exerciseLogs = exerciseLogs.map { if (it.exercise.id == exerciseId) it.copy(sets = change(it.sets)) else it }
)

internal fun ActiveWorkoutUiState.withSet(exerciseId: Int, setIndex: Int, change: (SetLog) -> SetLog): ActiveWorkoutUiState =
    withSets(exerciseId) { sets -> sets.mapIndexed { i, set -> if (i == setIndex) change(set) else set } }

private fun List<SetLog>.renumbered() = mapIndexed { i, set -> set.copy(setNumber = i + 1) }

/** The set goes, but stays in [ActiveWorkoutUiState.deletedSet] for Undo. */
internal fun ActiveWorkoutUiState.withDeletedSet(exerciseId: Int, setIndex: Int): ActiveWorkoutUiState {
    val removed = logOf(exerciseId)?.sets?.getOrNull(setIndex) ?: return this
    return withSets(exerciseId) { sets -> sets.filterIndexed { i, _ -> i != setIndex }.renumbered() }
        .copy(deletedSet = DeletedSet(exerciseId, setIndex, removed))
}

/** Undo: the swiped set back at its old position. */
internal fun ActiveWorkoutUiState.withRestoredSet(): ActiveWorkoutUiState {
    val deleted = deletedSet ?: return this
    return withSets(deleted.exerciseId) { sets ->
        sets.toMutableList().apply { add(deleted.index.coerceIn(0, size), deleted.set) }.renumbered()
    }.copy(deletedSet = null)
}

/** One open row fewer; [plannedKey] = it was this row of the template. */
internal fun ActiveWorkoutUiState.withoutRow(exerciseId: Int, plannedKey: Int?): ActiveWorkoutUiState = copy(
    pendingSetCounts = pendingSetCounts + (exerciseId to ((pendingSetCounts[exerciseId] ?: 1) - 1).coerceAtLeast(0)),
    plannedSets = plannedSets.without(exerciseId, plannedKey)
)

internal fun ActiveWorkoutUiState.withoutExercise(exerciseId: Int): ActiveWorkoutUiState = copy(
    exerciseLogs = workoutSupersets.clean(exerciseLogs.filter { it.exercise.id != exerciseId }).numbered(),
    pendingSetCounts = pendingSetCounts - exerciseId,
    plannedSets = plannedSets - exerciseId,
    targets = targets - exerciseId,
    templateNotes = templateNotes - exerciseId,
    previousPerformance = previousPerformance - exerciseId,
    openExerciseIds = openExerciseIds - exerciseId
)

/** Does nothing when it's already in the workout, except for its [previousSets]. */
internal fun ActiveWorkoutUiState.withAdded(
    exercise: Exercise, planned: List<PlannedSet>, note: String?, supersetGroup: Int?, previousSets: List<SetLog>
): ActiveWorkoutUiState {
    val state = copy(previousPerformance = previousPerformance + (exercise.id to previousSets))
    if (logOf(exercise.id) != null) return state
    return state.copy(
        exerciseLogs = exerciseLogs + ExerciseLog(
            exercise = exercise, sets = emptyList(), orderIndex = exerciseLogs.size, supersetGroup = supersetGroup
        ),
        pendingSetCounts = pendingSetCounts + (exercise.id to planned.size.coerceAtLeast(1)), // the plan, or one empty row
        plannedSets = if (planned.isEmpty()) plannedSets else plannedSets + (exercise.id to planned),
        targets = if (planned.isEmpty()) targets else targets + (exercise.id to planned.map { it.target }),
        templateNotes = if (note == null) templateNotes else templateNotes + (exercise.id to note)
    )
}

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
    val old = logOf(exerciseId) ?: return this
    if (old.sets.isNotEmpty() || logOf(exercise.id) != null) return this
    val planned = plannedSets[exerciseId]?.map {
        if (it.target.loadMode == TargetLoad.KG) it.target.copy(loadMode = TargetLoad.NONE, targetKg = null) else it.target
    }
    return copy(
        exerciseLogs = exerciseLogs.map { if (it.exercise.id == exerciseId) it.copy(exercise = exercise) else it },
        pendingSetCounts = pendingSetCounts - exerciseId + (exercise.id to (pendingSetCounts[exerciseId] ?: 1)),
        plannedSets = (plannedSets - exerciseId).let {
            if (planned == null) it else it + (exercise.id to planSets(planned, maxKg, exercise.weightStepKg))
        },
        targets = (targets - exerciseId).let { if (planned == null) it else it + (exercise.id to planned) },
        templateNotes = templateNotes - exerciseId,
        previousPerformance = previousPerformance - exerciseId + (exercise.id to previousSets),
        currentExerciseId = if (currentExerciseId == exerciseId) exercise.id else currentExerciseId,
        openExerciseIds = if (exerciseId in openExerciseIds) openExerciseIds - exerciseId + exercise.id else openExerciseIds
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
    val exercise = state.logOf(exerciseId)?.exercise ?: return this
    return this + (exerciseId to rows.afterTopSet(topSetKg, exercise.weightStepKg))
}

internal fun Map<Int, List<PlannedSet>>.without(exerciseId: Int, plannedKey: Int?): Map<Int, List<PlannedSet>> =
    if (plannedKey == null) this else this + (exerciseId to this[exerciseId].orEmpty().filterNot { it.key == plannedKey })
