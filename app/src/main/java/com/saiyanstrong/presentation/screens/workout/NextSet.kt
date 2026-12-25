package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.presentation.components.toNumberOrNull

// What comes next in the workout: for the bar at the bottom and the notification of the rest. Pure.

/** What a row is logged with; [kg] null = no weight typed and none to start from. */
internal data class RowValues(val kg: Double?, val reps: Int, val rpe: Float?, val isFailure: Boolean)

/** What the user typed counts, else what the row starts with. */
internal fun rowValues(start: RowStart, input: RowInput?): RowValues = RowValues(
    kg = (input?.kg?.toNumberOrNull() ?: start.kg)?.coerceAtLeast(0.0),
    reps = (input?.reps?.toIntOrNull() ?: start.reps).coerceAtLeast(1),
    rpe = input?.rpe, isFailure = input?.isFailure == true
)

/** What [row] is logged with when it's ticked now; null = it isn't an open row. */
internal fun ActiveWorkoutUiState.valuesOf(row: RowId, typed: Map<RowId, RowInput>): RowValues? {
    val rows = rowsOf(row.exerciseId)
    val index = rows.indexOfFirst { it.key == row.key }
    if (index < 0) return null
    val sets = logOf(row.exerciseId)?.sets.orEmpty()
    return rowValues(rowStarts(sets, rows, previousPerformance[row.exerciseId].orEmpty())[index], typed[row])
}

internal sealed interface BarContent {
    /** [place] = "set 3 of 8" or "warm-up 2 of 7". */
    data class NextSet(val row: RowId, val exerciseName: String, val place: String, val values: RowValues) : BarContent

    /** [doneName] null = nothing was ticked there. */
    data class NextExercise(val doneName: String?, val exerciseId: Int, val name: String) : BarContent

    data object AllDone : BarContent
}

/** The first open row of the exercise the user is in, else the next exercise with open rows. null = there is nothing to say. */
internal fun ActiveWorkoutUiState.barContent(typed: Map<RowId, RowInput>): BarContent? {
    val blocks = workoutSupersets.blocks(exerciseLogs)
    if (blocks.isEmpty()) return null
    val index = currentBlock().coerceAtLeast(0)
    nextIn(blocks[index])?.let { return nextSet(it, typed) }
    val next = (blocks.drop(index + 1) + blocks.take(index)).firstNotNullOfOrNull { nextIn(it) }
    if (next == null) return BarContent.AllDone.takeIf { exerciseLogs.any { it.sets.isNotEmpty() } }
    val doneName = blocks[index].takeIf { block -> block.any { it.sets.isNotEmpty() } }?.joinToString(" + ") { it.exercise.name }
    return BarContent.NextExercise(doneName, next.exercise.id, next.exercise.name)
}

/** In a superset the exercise that is behind in this round, with the warm-ups first: they have their own rounds. */
private fun ActiveWorkoutUiState.nextIn(block: List<ExerciseLog>): ExerciseLog? = block
    .filter { rowsOf(it.exercise.id).isNotEmpty() }
    .minWithOrNull(
        compareBy<ExerciseLog> { !rowsOf(it.exercise.id).first().isWarmup }
            .thenBy { log -> log.sets.count { it.isWarmup == rowsOf(log.exercise.id).first().isWarmup } }
    )

private fun ActiveWorkoutUiState.nextSet(log: ExerciseLog, typed: Map<RowId, RowInput>): BarContent.NextSet {
    val id = log.exercise.id
    val rows = rowsOf(id)
    val row = RowId(id, rows.first().key)
    val warmupsDone = log.sets.count { it.isWarmup }
    return BarContent.NextSet(
        row = row, exerciseName = log.exercise.name,
        // The same number as in the list.
        place = if (rows.first().isWarmup) "warm-up ${warmupsDone + 1} of ${warmupsDone + rows.count { it.isWarmup }}"
        else "set ${log.sets.size + 1} of ${log.sets.size + rows.size}",
        values = checkNotNull(valuesOf(row, typed))
    )
}

/** "160 kg × 1"; null = the kg is missing. */
internal val RowValues.text: String?
    get() = when (kg) {
        null -> null
        0.0 -> "$reps ${if (reps == 1) "rep" else "reps"}"
        else -> "${kg.kgText()} kg × $reps"
    }

/** For the notification: "Next: Deadlift, set 3 of 8, 160 kg × 1". */
internal fun BarContent.nextLine(): String = when (this) {
    is BarContent.NextSet -> listOfNotNull("Next: $exerciseName", place, values.text).joinToString(", ")
    is BarContent.NextExercise -> "Next: $name"
    BarContent.AllDone -> "All sets done"
}
