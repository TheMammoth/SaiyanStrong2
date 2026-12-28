package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.PickedStyle
import com.zudon.app.domain.model.RepeatOf
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.StyleRole
import com.zudon.app.domain.model.WorkoutDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** All sets of an earlier workout, and last time's numbers next to the right row. */
class RepeatTest {

    private val lifts = (1..2).associateWith { Exercise(it, "Lift $it", ExerciseCategory.HINGE, emptyList(), emptyList(), "", "") }
    private val lift = lifts.getValue(1)

    private fun set(kg: Double, reps: Int = 5, type: SetType = SetType.WORK, rpe: Float? = null) =
        SetLog(setNumber = 1, weightKg = kg, reps = reps, setType = type, rpe = rpe, timestampMs = 500)

    private val lastTime = listOf(set(60.0, 8, SetType.WARMUP), set(250.0, 1, SetType.TOP_SET, rpe = 9f), set(201.25, 3), set(200.0, 3))

    private fun repeated(id: Int, sets: List<SetLog>, group: Int?, state: ActiveWorkoutUiState = ActiveWorkoutUiState()) =
        state.withAdded(lifts.getValue(id), sameRows(sets, 2.5), null, group, sets, RepeatOf(1_000, sets.size))

    /** One empty row, and a last time. */
    private fun added(previousSets: List<SetLog> = lastTime) = ActiveWorkoutUiState().withAdded(lift, emptyList(), null, null, previousSets)

    private fun ActiveWorkoutUiState.tick(id: Int) =
        rowsOf(id).first().let { withTicked(id, it, set(it.weightKg ?: 0.0).copy(timestampMs = 1L + logOf(id)!!.sets.size)) }

    @Test
    fun `every set is a row with its kg, reps and type, without the RPE`() {
        val rows = repeated(1, lastTime, null).rowsOf(1)
        assertEquals(listOf(60.0, 250.0, 201.25, 200.0), rows.map { it.weightKg })
        assertEquals(listOf(8, 1, 3, 3), rows.map { it.target?.repsMin })
        assertEquals(listOf(SetType.WARMUP, SetType.TOP_SET, SetType.WORK, SetType.WORK), rows.map { it.setType })
        assertTrue(rows.all { it.target?.targetRpe == null })
    }

    @Test
    fun `a repeated workout is not a plan, and other kg follow no top set`() {
        val state = repeated(1, lastTime, null)
        assertEquals(emptyMap<Int, Any>(), state.targets)
        assertEquals(RepeatOf(1_000, 4), state.repeats[1])
        assertEquals(listOf(201.25, 200.0), state.tick(1).withTopSet(1, 300.0).rowsOf(1).drop(1).map { it.weightKg })
    }

    @Test
    fun `a superset comes back, and the rest starts after its last exercise`() {
        val state = repeated(2, List(1) { set(40.0) }, 7, repeated(1, List(2) { set(100.0) }, 7))
        assertEquals(listOf(7, 7), state.exerciseLogs.map { it.supersetGroup })
        val firstRound = state.tick(1)
        assertFalse(firstRound.startsRestAfter(1))
        // Lift 2 had one set, so nothing comes after the second set of lift 1.
        assertTrue(firstRound.tick(2).tick(1).startsRestAfter(1))
    }

    @Test
    fun `the line in the box`() {
        assertTrue(repeatLine(RepeatOf(1_000, 8)).endsWith(", 8 sets"))
        assertTrue(repeatLine(RepeatOf(1_000, 1)).endsWith(", 1 set"))
    }

    @Test
    fun `a repeated workout is in the draft`() {
        val state = repeated(1, lastTime, null)
        val draft: WorkoutDraft = state.toDraft(WorkoutStart(startedMs = 1), emptyMap())
        assertEquals(state, ActiveWorkoutUiState().withDraft(draft, lifts, mapOf(1 to lastTime)))
    }

    @Test
    fun `same as last time fills the rows and keeps what was done in them`() {
        val before = added().withRow(1, "row 0") { it.copy(restSec = 300, style = PickedStyle(7), analysisId = 44) }
        val state = before.withLastTime(1)
        // The row that was there keeps its key, and no two are the same. The numbers may have gaps.
        assertEquals("row 0", state.rowsOf(1).first().key)
        assertEquals(4, state.rowsOf(1).map { it.key }.toSet().size)
        assertEquals(listOf(60.0, 250.0, 201.25, 200.0), state.rowsOf(1).map { it.weightKg })
        val first = state.rowsOf(1).first()
        assertEquals(listOf(300, PickedStyle(7), 44L, SetType.WARMUP), listOf(first.restSec, first.style, first.analysisId, first.setType))
        assertEquals(RepeatOf(500, 4), state.repeats[1])
    }

    @Test
    fun `same as last time keeps rows beyond last time's sets`() {
        val five = (1..4).fold(added()) { state, _ -> state.withRows(1) { it + it.first().copy(key = state.nextRowKey(1)) } }
        val state = five.withLastTime(1)
        assertEquals(5, state.rowsOf(1).size)
        assertEquals(five.rowsOf(1).last(), state.rowsOf(1).last())
    }

    @Test
    fun `same as last time can be undone, also after a tick`() {
        val before = added()
        val filled = before.withLastTime(1)
        assertEquals(before, filled.withUndone())
        val ticked = filled.tick(1).withUndone()
        assertEquals(1, ticked.logOf(1)!!.sets.size)
        assertEquals(0, ticked.rowsOf(1).size)
    }

    @Test
    fun `same as last time does nothing after the first set or without a last time`() {
        val ticked = added().tick(1)
        assertEquals(ticked, ticked.withLastTime(1))
        assertEquals(added(emptyList()), added(emptyList()).withLastTime(1))
    }

    @Test
    fun `another exercise in its place is no repeat`() {
        assertEquals(emptyMap<Int, RepeatOf>(), repeated(1, lastTime, null).withReplaced(1, lifts.getValue(2), null, emptyList()).repeats)
        assertEquals(emptyMap<Int, RepeatOf>(), repeated(1, lastTime, null).withoutExercise(1).repeats)
    }

    private fun previousKg(previousSets: List<SetLog>, vararg types: SetType) = matchPrevious(types.toList(), previousSets).map { it?.weightKg }

    @Test
    fun `warm-ups go with warm-ups, the others with the others`() {
        val previous = listOf(set(60.0, type = SetType.WARMUP), set(100.0, type = SetType.WARMUP), set(200.0), set(210.0))
        assertEquals(listOf(60.0, 200.0, 210.0, null), previousKg(previous, SetType.WARMUP, SetType.TOP_SET, SetType.WORK, SetType.WORK))
        assertEquals(listOf(60.0, 100.0, null, 200.0), previousKg(previous, SetType.WARMUP, SetType.WARMUP, SetType.WARMUP, SetType.WORK))
        assertEquals(listOf(200.0), previousKg(previous, SetType.WORK))
    }

    @Test
    fun `without marked warm-ups the row number counts`() {
        val previous = listOf(set(60.0), set(200.0))
        assertEquals(listOf(60.0, 200.0, null), previousKg(previous, SetType.WARMUP, SetType.WORK, SetType.WORK))
        assertEquals(listOf<Double?>(null), previousKg(emptyList(), SetType.WORK))
    }

    @Test
    fun `a small row says what is set in it`() {
        assertEquals("RPE 8 · Top set", rowSummary(8f, SetType.TOP_SET, false, null, false))
        assertEquals("Back-off", rowSummary(null, SetType.BACKOFF, false, null, false))
        assertEquals("High bar · Video", rowSummary(null, SetType.WORK, false, "High bar", true))
        assertEquals("Video · 0.90 hp", rowSummary(null, SetType.WORK, false, null, true, "0.90 hp"))
        assertNull(rowSummary(null, SetType.WORK, false, null, false))
        // The letter W is enough. With an F in its place it isn't.
        assertNull(rowSummary(null, SetType.WARMUP, false, null, false))
        assertEquals("Warm-up", rowSummary(null, SetType.WARMUP, true, null, false))
    }

    @Test
    fun `only a style picked by hand has a name in a small row`() {
        val styles = listOf(
            LiftStyle(1, 1, "Competition", StyleRole.COMPETITION), LiftStyle(2, 1, "Gym", StyleRole.GYM), LiftStyle(3, 1, "High bar")
        )
        assertNull(handPickedStyle(styles, 2, reps = 5))
        assertEquals("Competition", handPickedStyle(styles, 1, reps = 5))
        assertEquals("High bar", handPickedStyle(styles, 3, reps = 1))
        assertEquals("No style", handPickedStyle(styles, null, reps = 5))
        assertNull(handPickedStyle(emptyList(), null, reps = 5))
    }
}
