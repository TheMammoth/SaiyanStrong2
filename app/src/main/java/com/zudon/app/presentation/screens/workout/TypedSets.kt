package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.RowInput
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.util.setNumbers

// What the user typed and nobody saved yet. Pure.

/** The kg and reps in the cells of a ticked set. */
data class TypedNumbers(val weightKg: Double, val reps: Int)

/**
 * New numbers in the cells of ticked sets, from the first key until they are saved. Not saved with every key: the back-off sets follow
 * a top set, so they would jump. A set is known by its time, because its place changes when another one is deleted.
 */
internal class TypedSets {
    private val typed = LinkedHashMap<Pair<Int, Long>, TypedNumbers>()

    /** null = the cells show what is saved. */
    fun put(exerciseId: Int, setMs: Long, numbers: TypedNumbers?) {
        if (numbers == null) typed.remove(exerciseId to setMs) else typed[exerciseId to setMs] = numbers
    }

    /** Empties it: what is taken is saved now, see [withTypedSets]. */
    fun takeAll(): Map<Pair<Int, Long>, TypedNumbers> = typed.toMap().also { typed.clear() }
}

/** Saves [typed]. A set that is gone or an open row again doesn't come back. */
internal fun ActiveWorkoutUiState.withTypedSets(
    typed: Map<Pair<Int, Long>, TypedNumbers>, styleFor: (exerciseId: Int, reps: Int) -> Long?
): ActiveWorkoutUiState = typed.entries.fold(this) { state, (id, numbers) ->
    val (exerciseId, setMs) = id
    val sets = state.logOf(exerciseId)?.sets.orEmpty()
    val index = sets.indexOfFirst { it.timestampMs == setMs }
    if (index < 0) state
    else state.withEdited(exerciseId, index, numbers.weightKg, numbers.reps, sets[index].rpe, sets[index].isFailure) { styleFor(exerciseId, it) }
}

/** Other numbers for a ticked set; [styleFor] = the automatic style, which follows the reps. "% of top set" follows a top set. */
internal fun ActiveWorkoutUiState.withEdited(
    exerciseId: Int, setIndex: Int, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean, styleFor: (reps: Int) -> Long?
): ActiveWorkoutUiState {
    val edited = withSet(exerciseId, setIndex) { set ->
        set.copy(
            weightKg = weightKg, reps = reps, rpe = rpe, isFailure = isFailure, volumeKg = weightKg * reps,
            // A style picked by hand stays.
            styleId = if (set.styleId == styleFor(set.reps)) styleFor(reps) else set.styleId
        )
    }
    val isTopSet = edited.logOf(exerciseId)?.sets?.getOrNull(setIndex)?.setType == SetType.TOP_SET
    return if (isTopSet) edited.withTopSet(exerciseId, weightKg) else edited
}

/**
 * The rows with numbers from the user that aren't ticked, as "Deadlift, set 4: 102.5 kg × 5". Not the rows as the app filled them in,
 * and not last time's numbers that were copied.
 */
internal fun ActiveWorkoutUiState.typedButNotTicked(typed: Map<RowId, RowInput>): List<String> = exerciseLogs.flatMap { log ->
    val id = log.exercise.id
    val rows = rowsOf(id)
    val previousSets = previousPerformance[id].orEmpty()
    val previous = matchPrevious(setTypesOf(id), previousSets).drop(log.sets.size)
    val numbers = setNumbers(setTypesOf(id)).drop(log.sets.size)
    val starts = rowStarts(log.sets, rows, previousSets)
    rows.mapIndexedNotNull { index, row ->
        val values = rowValues(starts[index], typed[RowId(id, row.key)] ?: return@mapIndexedNotNull null)
        val isFilledIn = values.kg == starts[index].kg && values.reps == starts[index].reps
        val isCopied = previous[index]?.let { it.weightKg == values.kg && it.reps == values.reps } == true
        if (isFilledIn || isCopied) null
        else "${log.exercise.name}, ${numbers[index].inText}: ${values.text ?: "${values.reps} reps, no kg"}"
    }
}

/** The one question before Finish; null = there is nothing to ask. */
internal data class FinishQuestion(val title: String, val message: String)

internal fun finishQuestion(typedRows: List<String>, hasOpenVideo: Boolean): FinishQuestion? {
    if (typedRows.isEmpty() && !hasOpenVideo) return null
    val typed = when {
        typedRows.isEmpty() -> null
        typedRows.size == 1 -> "This set isn't ticked:\n${typedRows.single()}"
        else -> "These sets aren't ticked:\n${typedRows.joinToString("\n")}"
    }
    val video = "A set with a video isn't ticked. If you finish now, the set and its video are gone.".takeIf { hasOpenVideo }
    val typedEnd = (if (typedRows.size == 1) "If you finish now, it's not saved." else "If you finish now, they're not saved.").takeIf { typed != null && video == null }
    return FinishQuestion(
        if (typedRows.size > 1) "Finish without these sets?" else "Finish without this set?", listOfNotNull(typed, video, typedEnd).joinToString("\n\n")
    )
}
