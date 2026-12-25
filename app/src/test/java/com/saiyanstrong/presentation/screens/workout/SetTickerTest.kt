package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.usecase.LogSetUseCase
import com.saiyanstrong.util.rest.RestTimerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetTickerTest {

    private val deadlift = Exercise(1, "Deadlift", ExerciseCategory.HINGE, emptyList(), emptyList(), "", "", restTimerSec = 240)
    private val row = Exercise(2, "Barbell row", ExerciseCategory.PULL, emptyList(), emptyList(), "", "")
    private val top = TemplateSet(SetType.TOP_SET, 1, loadMode = TargetLoad.KG, targetKg = 160.0, restSec = 300)

    private var nowMs = 100_000L
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val rest = RestTimerController(scope, playTick = {}, sayGo = {}, keepRunning = {}, save = {}, now = { nowMs })
    private val state = MutableStateFlow(ActiveWorkoutUiState())
    private val inputs = RowInputs()
    private val ticker = SetTicker(state, inputs, rest, LogSetUseCase(), liftStyles = { emptyMap() }, defaultRestSeconds = { 90 }, now = { nowMs })
    private val first = RowId(1, rowKey(0))

    @After
    fun stop() = scope.cancel()

    private fun sets(exerciseId: Int = 1) = state.value.logOf(exerciseId)!!.sets

    private fun plan(vararg targets: TemplateSet) {
        state.value = state.value.withAdded(deadlift, planRows(targets.toList(), maxKg = null, stepKg = 2.5), null, null, emptyList())
    }

    @Test
    fun `a filmed set has the typed numbers, its type and the time of STOP`() {
        plan(top, top)
        inputs[first] = RowInput(kg = "162.5", reps = "2", rpe = 9f)
        ticker.onFilmed(first, stoppedMs = 99_000)
        val set = sets().single()
        assertEquals(162.5, set.weightKg, 0.0)
        assertEquals(2, set.reps)
        assertEquals(9f, set.rpe)
        assertEquals(SetType.TOP_SET, set.setType)
        assertEquals(99_000L, set.timestampMs)
        assertNull(inputs[first])
    }

    @Test
    fun `the rest counts from STOP, with the set's own length`() {
        plan(top, top)
        ticker.onFilmed(first, stoppedMs = 99_000)
        val running = rest.state.value.rest!!
        assertEquals(99_000L + 300_000, running.endsMs)
        assertEquals(99_000L, running.setMs)
        assertEquals(300, running.totalSec)
    }

    @Test
    fun `filming the same row again doesn't tick a second set`() {
        plan(top, top)
        ticker.onFilmed(first, stoppedMs = 99_000)
        ticker.onFilmed(first, stoppedMs = 100_000)
        assertEquals(1, sets().size)
        assertEquals(99_000L, sets().single().timestampMs)
    }

    @Test
    fun `the camera gets the same set and the place it will have, and nothing is ticked yet`() {
        plan(top, top)
        ticker.onFilmed(first, stoppedMs = 90_000)
        val (index, set) = ticker.setToFilm(RowId(1, rowKey(1)))!!
        assertEquals(1, index)
        assertEquals(1, sets().size)
        ticker.onFilmed(RowId(1, rowKey(1)), stoppedMs = nowMs)
        assertEquals(set, sets()[index].copy(row = null))
    }

    @Test
    fun `a row without kg can't be filmed or ticked`() {
        plan(TemplateSet(SetType.WORK, 5, loadMode = TargetLoad.PERCENT, targetPercent = 80.0))
        assertNull(ticker.setToFilm(first))
        ticker.onFilmed(first, stoppedMs = 99_000)
        assertEquals(0, sets().size)
    }

    @Test
    fun `in a superset the rest starts after the last exercise`() {
        val rows = { listOf(OpenRow(rowKey(0), weightKg = 100.0, reps = 5)) }
        state.value = state.value.withAdded(deadlift, rows(), null, 1, emptyList()).withAdded(row, rows(), null, 1, emptyList())
        ticker.onFilmed(first, stoppedMs = 98_000)
        assertNull(rest.state.value.rest)
        ticker.onFilmed(RowId(2, rowKey(0)), stoppedMs = 99_000)
        assertEquals(99_000L + 90_000, rest.state.value.rest!!.endsMs)
    }

    @Test
    fun `the saved workout has the filmed set and its rest at once`() {
        plan(top, top)
        ticker.onFilmed(first, stoppedMs = 99_000)
        val draft = state.value.copy(rest = rest.state.value.rest).toDraft(WorkoutStart(startedMs = 1), inputs.all.value)
        assertEquals(99_000L, draft.exercises.single().sets.single().timestampMs)
        assertEquals(99_000L + 300_000, draft.rest!!.endsMs)
        assertEquals(1, draft.exercises.single().currentRows.size)
    }

    @Test
    fun `the second tap of a double tap on the red tick doesn't log the set again`() {
        plan(top)
        ticker.onFilmed(first, stoppedMs = 90_000)
        ticker.onUntick(1, setMs = 90_000, weightKg = 160.0, reps = 1)
        ticker.onTick(first, RowValues(160.0, 1, null, false))
        assertEquals(0, sets().size)
        nowMs += 1_000
        ticker.onTick(first, RowValues(160.0, 1, null, false))
        assertEquals(1, sets().size)
    }
}
