package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.WarmupGoal
import com.saiyanstrong.domain.model.WarmupSet
import com.saiyanstrong.domain.model.WarmupStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Warm-up sets as rows above the work sets. */
class WarmupRowsTest {

    private val lift = Exercise(1, "Squat", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "")
    private val warmups = listOf(WarmupSet(0, 20.0, 5), WarmupSet(1, 110.0, 5), WarmupSet(2, 220.0, 1))

    private fun set(kg: Double, reps: Int = 5, type: SetType = SetType.WORK) =
        SetLog(setNumber = 1, weightKg = kg, reps = reps, setType = type, timestampMs = 500)

    /** Two empty rows; last time 240 × 1 and 200 × 3. */
    private fun workout(previousSets: List<SetLog> = listOf(set(240.0, 1), set(200.0, 3))) = ActiveWorkoutUiState()
        .withAdded(lift, emptyList(), null, null, previousSets).withRows(1) { listOf(OpenRow("row 0"), OpenRow("row 1")) }

    private fun ActiveWorkoutUiState.warmedUp(sets: List<WarmupSet> = warmups, inputs: Map<String, RowInput> = emptyMap()) =
        withWarmups(1, sets, restSec = 120, inputs = inputs)

    private fun ActiveWorkoutUiState.starts() = rowStarts(logOf(1)!!.sets, rowsOf(1), previousPerformance[1].orEmpty())
    private fun ActiveWorkoutUiState.keys() = rowsOf(1).map { it.key }

    /** Ticks the first row as it is. */
    private fun ActiveWorkoutUiState.tick(atMs: Long): ActiveWorkoutUiState {
        val row = rowsOf(1).first()
        val start = starts().first()
        return withTicked(1, row, SetLog(setNumber = 1, weightKg = start.kg!!, reps = start.reps, setType = row.setType, timestampMs = atMs))
    }

    @Test
    fun `they come above the work sets, with new keys and their own rest`() {
        val state = workout().warmedUp()
        assertEquals(listOf("row 2", "row 3", "row 4", "row 0", "row 1"), state.keys())
        val added = state.rowsOf(1).take(3)
        assertEquals(listOf(20.0, 110.0, 220.0), added.map { it.weightKg })
        assertEquals(listOf(5, 5, 1), added.map { it.target?.repsMin })
        assertTrue(added.all { it.setType == SetType.WARMUP && it.restSec == 120 })
    }

    @Test
    fun `the work sets keep the numbers they showed`() {
        val before = workout()
        assertEquals(listOf(RowStart(240.0, 1), RowStart(200.0, 3)), before.starts())
        assertEquals(before.starts(), before.warmedUp().starts().drop(3))
    }

    @Test
    fun `a work set keeps its kg after the last warm-up`() {
        val state = workout().warmedUp().tick(1).tick(2).tick(3)
        assertEquals(listOf(RowStart(240.0, 1), RowStart(200.0, 3)), state.starts())
        // From work set to work set it still goes on with the same numbers.
        assertEquals(listOf(RowStart(240.0, 1)), state.tick(4).starts())
    }

    @Test
    fun `a planned work set without a kg stays empty`() {
        val percent = TemplateSet(repsMin = 3, loadMode = TargetLoad.PERCENT, targetPercent = 90.0)
        val state = ActiveWorkoutUiState().withAdded(lift, planRows(listOf(percent), null, 2.5), null, null, emptyList()).warmedUp()
        assertEquals(RowStart(null, 3), state.starts().last())
    }

    @Test
    fun `they replace the open ones, but not a ticked one and not one with a video`() {
        val first = workout().warmedUp().tick(1)
        val video = first.withRow(1, "row 3") { it.copy(analysisId = 44) }
        val state = video.warmedUp(warmups.drop(2))
        assertEquals(listOf("row 2"), state.logOf(1)!!.sets.map { it.row?.key })
        assertEquals(listOf("row 3", "row 5", "row 0", "row 1"), state.keys())
    }

    @Test
    fun `undo brings the old ones back`() {
        val first = workout().warmedUp().copy(undo = null)
        val inputs = mapOf("row 3" to RowInput(kg = "115"))
        val second = first.warmedUp(warmups.take(1), inputs)
        assertEquals(listOf("row 5", "row 0", "row 1"), second.keys())
        assertEquals(inputs, (second.undo as AddedWarmups).inputs)
        assertEquals(first, second.withUndone())
        assertEquals(listOf("row 0", "row 1"), workout().warmedUp().withUndone().keys())
    }

    @Test
    fun `undo leaves a ticked one and a new row`() {
        val ticked = workout().warmedUp().tick(1)
        val state = ticked.withRows(1) { it + OpenRow(ticked.nextRowKey(1)) }.withUndone()
        assertEquals(1, state.logOf(1)!!.sets.size)
        assertEquals(listOf("row 0", "row 1", "row 5"), state.keys())
    }

    @Test
    fun `nothing happens without a work set or without sets`() {
        val onlyWarmups = workout().withRows(1) { rows -> rows.map { it.copy(setType = SetType.WARMUP) } }
        assertEquals(onlyWarmups, onlyWarmups.warmedUp())
        assertEquals(workout(), workout().warmedUp(emptyList()))
    }

    @Test
    fun `same as last time after the warm-ups brings only the work sets`() {
        val last = listOf(set(60.0, type = SetType.WARMUP), set(240.0, 1), set(200.0, 3), set(200.0, 3))
        val state = workout(last).warmedUp().withLastTime(1)
        assertEquals(listOf(20.0, 110.0, 220.0, 240.0, 200.0, 200.0), state.rowsOf(1).map { it.weightKg })
        assertEquals(3, state.rowsOf(1).count { it.isWarmup })
        assertEquals(workout(last).warmedUp().keys(), state.withUndone().keys())
    }

    private fun goal(state: ActiveWorkoutUiState, typed: Map<String, RowInput> = emptyMap()): WarmupGoal? = warmupGoal(
        WarmupStart.EMPTY_BAR, state.logOf(1)!!.sets, state.rowsOf(1), state.previousPerformance[1].orEmpty(), typed::get, 2.5
    )

    @Test
    fun `the work set is the first open row that isn't a warm-up, with what is typed`() {
        assertEquals(WarmupGoal(240.0, 1, WarmupStart.EMPTY_BAR, 2.5), goal(workout()))
        assertEquals(WarmupGoal(250.5, 2, WarmupStart.EMPTY_BAR, 2.5), goal(workout(), mapOf("row 0" to RowInput(kg = "250.5", reps = "2"))))
        assertEquals(WarmupGoal(240.0, 1, WarmupStart.EMPTY_BAR, 2.5, doneKg = 110.0), goal(workout().warmedUp().tick(1).tick(2)))
    }

    @Test
    fun `no kg in the work row`() {
        val percent = TemplateSet(repsMin = 3, loadMode = TargetLoad.PERCENT, targetPercent = 90.0)
        val state = ActiveWorkoutUiState().withAdded(lift, planRows(listOf(percent), null, 2.5), null, null, emptyList())
        assertNull(goal(state))
        assertEquals(180.0, goal(state, mapOf("row 0" to RowInput(kg = "180")))!!.weightKg, 0.0)
    }

    /** A superset: [first] and [second] are the ticked and the open sets of its two exercises. */
    private fun superset(first: Pair<List<SetType>, List<SetType>>, second: Pair<List<SetType>, List<SetType>>) = ActiveWorkoutUiState(
        exerciseLogs = listOf(first, second).mapIndexed { i, (ticked, _) ->
            ExerciseLog(exercise = lift.copy(id = i + 1), sets = ticked.map { set(50.0, type = it) }, orderIndex = i, supersetGroup = 1)
        },
        openRows = listOf(first, second).mapIndexed { i, (_, open) -> i + 1 to open.mapIndexed { n, type -> OpenRow(rowKey(n), type) } }.toMap()
    )

    @Test
    fun `in a superset warm-ups and work sets have their own rounds`() {
        val (warmup, work) = SetType.WARMUP to SetType.WORK
        // The other exercise has no warm-ups: rest right away.
        assertTrue(superset(listOf(warmup) to listOf(work), emptyList<SetType>() to listOf(work)).startsRestAfter(1))
        // It still has its own first warm-up to do.
        assertFalse(superset(listOf(warmup) to listOf(work), emptyList<SetType>() to listOf(warmup, work)).startsRestAfter(1))
        assertTrue(superset(listOf(warmup, warmup) to listOf(work), listOf(warmup) to listOf(work)).startsRestAfter(1))
        // The first work set of the round, whatever the number of warm-ups before it.
        assertFalse(superset(listOf(warmup, warmup, work) to emptyList(), listOf(warmup) to listOf(work)).startsRestAfter(1))
        assertTrue(superset(listOf(work) to listOf(work), listOf(warmup, work) to listOf(work)).startsRestAfter(2))
    }
}
