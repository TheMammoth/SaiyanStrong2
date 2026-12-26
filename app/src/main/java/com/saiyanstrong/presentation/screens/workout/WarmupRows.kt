package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.WarmupGoal
import com.saiyanstrong.domain.model.WarmupSet
import com.saiyanstrong.domain.model.WarmupStart
import com.saiyanstrong.presentation.components.toNumberOrNull

// Warm-up sets are normal rows of type Warm-up, above the work sets. Pure, like WorkoutChanges.

internal val OpenRow.isWarmup: Boolean get() = setType == SetType.WARMUP
internal val SetLog.isWarmup: Boolean get() = setType == SetType.WARMUP

/** It has its own kg: from the warm-up sheet, a plan or an earlier workout, and not an empty row the user marked. */
internal val OpenRow.isAddedWarmup: Boolean get() = isWarmup && target != null

/** Another warm-up may take its place. One with a video always stays. */
internal val OpenRow.isReplaceableWarmup: Boolean get() = isWarmup && analysisId == null && clip == null

/** The work set to warm up for: the first open row that isn't a warm-up. */
internal fun List<OpenRow>.workRow(): OpenRow? = firstOrNull { !it.isWarmup }

/** The work set as its row shows it, with what is typed in it. null = its kg isn't known, or no work set is open. */
internal fun warmupGoal(
    start: WarmupStart, sets: List<SetLog>, rows: List<OpenRow>, previousSets: List<SetLog>, typed: (rowKey: String) -> RowInput?, stepKg: Double
): WarmupGoal? {
    val index = rows.indexOfFirst { !it.isWarmup }
    if (index < 0) return null
    val shown = rowStarts(sets, rows, previousSets)[index]
    val input = typed(rows[index].key)
    return WarmupGoal(
        weightKg = input?.kg?.toNumberOrNull()?.coerceAtLeast(0.0) ?: shown.kg ?: return null,
        reps = (input?.reps?.toIntOrNull() ?: shown.reps).coerceAtLeast(1),
        start = start, stepKg = stepKg, doneKg = sets.lastOrNull { it.isWarmup }?.weightKg
    )
}

/**
 * Puts [warmups] above the work sets, in the place of those that aren't ticked yet. Ticked sets never change, and the other rows keep
 * the kg and reps they show now: with more rows above them, "last time's set with the same number" would be another one.
 * [inputs] = what was typed in the warm-ups that go, for Undo.
 */
internal fun ActiveWorkoutUiState.withWarmups(
    exerciseId: Int, warmups: List<WarmupSet>, restSec: Int, inputs: Map<String, RowInput>
): ActiveWorkoutUiState {
    val log = logOf(exerciseId) ?: return this
    val before = rowsOf(exerciseId)
    if (warmups.isEmpty() || before.workRow() == null) return this
    val shown = rowStarts(log.sets, before, previousPerformance[exerciseId].orEmpty())
    val left = before.mapIndexed { i, row ->
        if (row.isWarmup || row.isWeightMissing) row
        else row.copy(weightKg = shown[i].kg, reps = if (row.target == null) shown[i].reps else row.reps)
    }.filterNot { it.isReplaceableWarmup }
    val firstNew = nextRowNumber(exerciseId)
    val added = warmups.mapIndexed { i, set ->
        OpenRow(
            rowKey(firstNew + i), SetType.WARMUP, weightKg = set.weightKg, restSec = restSec,
            target = TemplateSet(SetType.WARMUP, set.reps, loadMode = TargetLoad.KG, targetKg = set.weightKg)
        )
    }
    val place = left.indexOfFirst { !it.isWarmup }
    return withRows(exerciseId) { left.take(place) + added + left.drop(place) }
        .copy(undo = AddedWarmups(exerciseId, before, added.map { it.key }.toSet(), inputs))
}

/** Undo: the added rows go, unless they are ticked, and the replaced ones are back in their place. */
internal fun List<OpenRow>.withoutAdded(undo: AddedWarmups): List<OpenRow> {
    val left = filterNot { it.key in undo.newKeys }
    val old = undo.before.mapNotNull { row -> left.firstOrNull { it.key == row.key } ?: row.takeIf { it.isReplaceableWarmup } }
    return old + left.filter { row -> undo.before.none { it.key == row.key } }
}
