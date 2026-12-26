package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.PickedStyle
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.RunningRest
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.usecase.LogSetUseCase
import com.saiyanstrong.util.rest.RestTimerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Turns a row into a logged set and back, and starts the rest that comes with it. The same for a tap on the tick and for a filmed set. */
internal class SetTicker(
    private val uiState: MutableStateFlow<ActiveWorkoutUiState>,
    private val rowInputs: RowInputs,
    private val rest: RestTimerController,
    private val logSetUseCase: LogSetUseCase,
    private val liftStyles: () -> Map<Int, List<LiftStyle>>,
    private val defaultRestSeconds: () -> Int,
    private val now: () -> Long = System::currentTimeMillis
) {
    /** The last time a set was unticked. */
    private var untickedMs = 0L

    /** The style a new set gets: the one picked by hand for the set or in this workout, else by rep count. */
    fun styleFor(state: ActiveWorkoutUiState, exerciseId: Int, reps: Int, picked: PickedStyle? = null): Long? = when {
        picked != null -> picked.id
        exerciseId in state.pickedStyles -> state.pickedStyles[exerciseId]
        else -> LiftStyle.forReps(liftStyles()[exerciseId].orEmpty(), reps)?.id
    }

    fun onTick(id: RowId, values: RowValues) {
        val nowMs = now()
        // Just unticked: the second tap of a double tap.
        if (nowMs - untickedMs in 0 until DOUBLE_TAP_MS) return
        tick(id, values, nowMs)
    }

    /** STOP was tapped at [stoppedMs]: its set and its rest count from there. Does nothing for a row that is ticked already. */
    fun onFilmed(id: RowId, stoppedMs: Long) {
        uiState.value.valuesOf(id, rowInputs.all.value)?.let { tick(id, it, stoppedMs) }
    }

    /** The set that filming [id] will log, and its place in the list; null = its kg is missing. */
    fun setToFilm(id: RowId): Pair<Int, SetLog>? {
        val state = uiState.value
        val row = state.rowsOf(id.exerciseId).firstOrNull { it.key == id.key } ?: return null
        val values = state.valuesOf(id, rowInputs.all.value) ?: return null
        return state.logOf(id.exerciseId)?.sets.orEmpty().size to (setFrom(state, id.exerciseId, row, values, now()) ?: return null)
    }

    private fun setFrom(state: ActiveWorkoutUiState, exerciseId: Int, row: OpenRow, values: RowValues, atMs: Long): SetLog? {
        val kg = values.kg ?: return null
        val setNumber = state.logOf(exerciseId)?.sets.orEmpty().size + 1
        return logSetUseCase.execute(setNumber, kg, values.reps, values.rpe, values.isFailure).copy(
            timestampMs = atMs, setType = row.setType, styleId = styleFor(state, exerciseId, values.reps, row.style), analysisId = row.analysisId,
            clip = row.clip
        )
    }

    private fun tick(id: RowId, values: RowValues, atMs: Long) {
        val state = uiState.value
        val row = state.rowsOf(id.exerciseId).firstOrNull { it.key == id.key } ?: return
        val set = setFrom(state, id.exerciseId, row, values, atMs) ?: return
        uiState.update { it.withTicked(id.exerciseId, row, set).workingOn(id.exerciseId) }
        rowInputs[id] = null
        if (uiState.value.startsRestAfter(id.exerciseId)) startRest(id.exerciseId, row.restSec ?: restSecondsFor(id.exerciseId), set.timestampMs, atMs)
        else rest.stop() // straight on to the next exercise of the superset
    }

    fun onUntick(exerciseId: Int, setMs: Long, weightKg: Double, reps: Int) {
        val state = uiState.value
        val nowMs = now()
        if (nowMs - setMs in 0 until DOUBLE_TAP_MS) return
        val set = state.logOf(exerciseId)?.sets?.firstOrNull { it.timestampMs == setMs } ?: return
        untickedMs = nowMs
        val rowKey = set.row?.key ?: state.nextRowKey(exerciseId)
        // The automatic style follows the rep count, so only a hand-picked one is kept.
        val style = if (set.styleId == styleFor(state, exerciseId, set.reps)) null else PickedStyle(set.styleId)
        // First, because the row reads it once, when it appears.
        rowInputs[RowId(exerciseId, rowKey)] = RowInput(weightKg.kgText(), "$reps", set.rpe, set.isFailure)
        uiState.update { it.withUnticked(exerciseId, setMs, rowKey, style).workingOn(exerciseId) }
        rest.onUnticked(setMs)
    }

    /** Per-exercise rest override, else the user's global default. */
    private fun restSecondsFor(exerciseId: Int): Int = uiState.value.logOf(exerciseId)?.exercise?.restTimerSec ?: defaultRestSeconds()

    fun startRest(exerciseId: Int, seconds: Int, setMs: Long?, fromMs: Long = now()) =
        rest.start(RunningRest(exerciseId, fromMs + seconds * 1_000L, setMs, totalSec = seconds))

    private companion object {
        /** A second tap this soon doesn't undo the first one. */
        const val DOUBLE_TAP_MS = 500L
    }
}
