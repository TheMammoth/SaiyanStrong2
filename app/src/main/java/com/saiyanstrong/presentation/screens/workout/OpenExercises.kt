package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.ExerciseLog

// Which exercises are open panels and which are closed rows. A superset opens and closes as one. Pure.

/** A short workout has no closed rows. */
private const val ALL_OPEN_UP_TO = 3

internal fun ActiveWorkoutUiState.isOpen(block: List<ExerciseLog>): Boolean =
    exerciseLogs.size <= ALL_OPEN_UP_TO || block.any { it.exercise.id in openExerciseIds }

/**
 * The user ticks or types in [exerciseId]: the others close, so an exercise never closes while it's being used. Once all its
 * rows are ticked the next exercise with rows left opens too; the first closes when the user goes on there.
 */
internal fun ActiveWorkoutUiState.workingOn(exerciseId: Int): ActiveWorkoutUiState {
    val blocks = workoutSupersets.blocks(exerciseLogs)
    val index = blocks.indexOfFirst { block -> block.any { it.exercise.id == exerciseId } }
    if (index < 0) return this
    val next = if (hasRowsLeft(blocks[index])) null
    else (blocks.drop(index + 1) + blocks.take(index)).firstOrNull { hasRowsLeft(it) }
    return copy(currentExerciseId = exerciseId, openExerciseIds = idsOf(blocks[index]) + next?.let(::idsOf).orEmpty())
}

/** A tap on a closed row, or a new exercise: it opens, the others stay as they are. */
internal fun ActiveWorkoutUiState.withOpened(exerciseId: Int): ActiveWorkoutUiState {
    val block = workoutSupersets.blocks(exerciseLogs).firstOrNull { block -> block.any { it.exercise.id == exerciseId } } ?: return this
    return copy(currentExerciseId = exerciseId, openExerciseIds = openExerciseIds + idsOf(block))
}

/** At the start: the exercise with the newest set, else the first one. */
internal fun ActiveWorkoutUiState.withFirstOpen(): ActiveWorkoutUiState {
    val newest = exerciseLogs.filter { it.sets.isNotEmpty() }.maxByOrNull { log -> log.sets.maxOf { it.timestampMs } }
    return (newest ?: exerciseLogs.firstOrNull())?.let { workingOn(it.exercise.id) } ?: this
}

/** The place of the exercise being done among the supersets and single exercises, or -1. */
internal fun ActiveWorkoutUiState.currentBlock(): Int =
    workoutSupersets.blocks(exerciseLogs).indexOfFirst { block -> block.any { it.exercise.id == currentExerciseId } }

private fun ActiveWorkoutUiState.hasRowsLeft(block: List<ExerciseLog>) = block.any { (pendingSetCounts[it.exercise.id] ?: 0) > 0 }

private fun idsOf(block: List<ExerciseLog>): Set<Int> = block.map { it.exercise.id }.toSet()
