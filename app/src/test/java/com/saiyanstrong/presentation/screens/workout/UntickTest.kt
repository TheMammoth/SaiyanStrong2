package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.PickedStyle
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UntickTest {

    private val lift = Exercise(1, "Deadlift", ExerciseCategory.HINGE, emptyList(), emptyList(), "", "")
    private val top = TemplateSet(SetType.TOP_SET, 1, loadMode = TargetLoad.KG, targetKg = 200.0, restSec = 300)
    private val backOff = TemplateSet(SetType.BACKOFF, 5, loadMode = TargetLoad.TOP_SET_PERCENT, targetPercent = 80.0)

    private fun workout(vararg targets: TemplateSet) =
        ActiveWorkoutUiState().withAdded(lift, planRows(targets.toList(), maxKg = null, stepKg = 2.5), null, null, emptyList())

    private fun emptyRows(count: Int) = ActiveWorkoutUiState()
        .withAdded(lift, emptyList(), null, null, emptyList()).withRows(1) { List(count) { OpenRow(rowKey(it)) } }

    /** Ticks the first row; its set gets the time [atMs]. */
    private fun ActiveWorkoutUiState.tick(kg: Double, atMs: Long, analysisId: Long? = null): ActiveWorkoutUiState {
        val row = rowsOf(1).first()
        val set = SetLog(setNumber = sets().size + 1, weightKg = kg, reps = 5, timestampMs = atMs, setType = row.setType, analysisId = analysisId ?: row.analysisId)
        return withTicked(1, row, set)
    }

    private fun ActiveWorkoutUiState.untick(setMs: Long, style: PickedStyle? = null) = withUnticked(1, setMs, nextRowKey(1), style)
    private fun ActiveWorkoutUiState.sets() = logOf(1)!!.sets
    private fun ActiveWorkoutUiState.kg() = rowsOf(1).map { it.weightKg }

    @Test
    fun `the last set comes back exactly where it was, and can be ticked again`() {
        val before = workout(top, backOff).tick(200.0, atMs = 1)
        val state = before.tick(160.0, atMs = 2)
        assertEquals(before, state.untick(2))
        assertEquals(state, state.untick(2).tick(160.0, atMs = 2))
    }

    @Test
    fun `a set in the middle becomes the first open row, the others move up`() {
        val state = emptyRows(4).tick(100.0, 1).tick(110.0, 2).tick(120.0, 3).untick(2)
        assertEquals(listOf(100.0, 120.0), state.sets().map { it.weightKg })
        assertEquals(listOf(1, 2), state.sets().map { it.setNumber })
        assertEquals(listOf("row 1", "row 3"), state.rowsOf(1).map { it.key })
    }

    @Test
    fun `it keeps its plan, its type, its own rest and its style`() {
        val row = workout(top, backOff).tick(205.0, 1).untick(1, PickedStyle(7)).rowsOf(1).first()
        assertEquals(top, row.target)
        assertEquals(SetType.TOP_SET, row.setType)
        assertEquals(300, row.restSec)
        assertEquals(PickedStyle(7), row.style)
    }

    @Test
    fun `a type changed after ticking stays`() {
        val state = emptyRows(1).tick(60.0, 1).withSet(1, 0) { it.copy(setType = SetType.WARMUP) }.untick(1)
        assertEquals(SetType.WARMUP, state.rowsOf(1).single().setType)
    }

    @Test
    fun `percent of top set goes back to the plan`() {
        val ticked = workout(top, backOff, backOff).tick(220.0, 1)
        assertEquals(listOf(175.0, 175.0), ticked.kg())
        assertEquals(listOf(200.0, 160.0, 160.0), ticked.untick(1).kg())
    }

    @Test
    fun `percent of top set goes back to the top set before it`() {
        val state = workout(top, top, backOff).tick(200.0, 1).tick(225.0, 2)
        assertEquals(listOf(180.0), state.kg())
        assertEquals(listOf(200.0, 160.0), state.untick(2).kg())
    }

    @Test
    fun `without a planned top set the kg is unknown again`() {
        val ticked = workout(top.copy(loadMode = TargetLoad.NONE, targetKg = null), backOff).tick(200.0, 1)
        assertEquals(listOf(160.0), ticked.kg())
        assertNull(ticked.untick(1).rowsOf(1).last().weightKg)
    }

    @Test
    fun `the video goes with the row and is there again after ticking`() {
        val open = emptyRows(1).tick(250.0, 1, analysisId = 44).untick(1)
        assertEquals(listOf(44L), open.openVideos())
        val again = open.tick(250.0, 2)
        assertEquals(emptyList<Long>(), again.openVideos())
        assertEquals(44L, again.sets().single().analysisId)
    }

    @Test
    fun `an exercise with a video can't be replaced`() {
        val open = emptyRows(1).tick(250.0, 1, analysisId = 44).untick(1)
        assertEquals(open, open.withReplaced(1, lift.copy(id = 2), null, emptyList()))
    }

    @Test
    fun `an empty row below starts with the kg and reps of the ticked one, a planned row doesn't`() {
        val empty = emptyRows(3).tick(101.25, 1).rowsOf(1)
        assertEquals(listOf(101.25, null), empty.map { it.weightKg })
        assertEquals(listOf(5, null), empty.map { it.reps })
        assertEquals(listOf(200.0), workout(top, top).tick(150.0, 1).kg())
    }

    @Test
    fun `its own rest moves with a row`() {
        val state = emptyRows(4).withOwnRest(1, "row 1", 300).withOwnRest(1, "row 3", 360)
        assertEquals(listOf(300, null, 360), state.tick(100.0, 1).rowsOf(1).map { it.restSec })
        val swiped = state.withoutRow(1, "row 1", null)
        assertEquals(listOf(null, null, 360), swiped.rowsOf(1).map { it.restSec })
        assertEquals(listOf(null, 300, null, 360), swiped.withUndone().rowsOf(1).map { it.restSec })
    }

    @Test
    fun `the rest after the last ticked set`() {
        val state = emptyRows(2).withOwnRest(1, "row 0", 300)
        assertEquals(90, state.restAfterLastSet(1, defaultSeconds = 90))
        assertEquals(300, state.tick(100.0, 1).restAfterLastSet(1, 90))
        assertEquals(240, state.tick(100.0, 1).withOwnRest(1, null, 240).restAfterLastSet(1, 90))
        assertEquals(90, state.tick(100.0, 1).withoutOwnRest(1).restAfterLastSet(1, 90))
        assertEquals(240, state.tick(100.0, 1).withOwnRest(1, null, 240).untick(1).rowsOf(1).first().restSec)
    }

    @Test
    fun `undo puts back a row and a set`() {
        val state = emptyRows(3).tick(100.0, 1).tick(110.0, 2)
        assertEquals(state, state.withDeletedSet(1, 0).withUndone())
        assertEquals(state, state.withoutRow(1, "row 2", RowInput(kg = "120")).withUndone())
    }

    @Test
    fun `a new row never gets the key of a set or of a row that can come back`() {
        val state = emptyRows(2).tick(100.0, 1)
        assertEquals("row 2", state.nextRowKey(1))
        assertEquals("row 2", state.withoutRow(1, "row 1", null).nextRowKey(1))
        assertEquals("row 0", ActiveWorkoutUiState().nextRowKey(1))
    }

    @Test
    fun `a tick in the bar can be undone there, until its set is unticked`() {
        val state = emptyRows(3).tick(100.0, 1).tick(110.0, 2)
        assertEquals(TickedSet(1, setMs = 2, setNumber = 2), state.withTickedInBar(1, "row 1").undo)
        assertNull(state.withTickedInBar(1, "row 2").undo) // it wasn't logged
        assertNull(state.withTickedInBar(1, "row 1").untick(2).undo)
        assertEquals(TickedSet(1, 2, 2), state.withTickedInBar(1, "row 1").untick(1).undo)
    }
}
