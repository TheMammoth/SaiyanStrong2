package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.RowInput
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextSetTest {

    private fun log(id: Int, sets: Int, group: Int? = null, warmups: Int = 0) = ExerciseLog(
        exercise = Exercise(id, "Lift $id", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", ""), orderIndex = id - 1, supersetGroup = group,
        sets = List(sets) {
            SetLog(setNumber = it + 1, weightKg = 160.0, reps = 1, setType = if (it < warmups) SetType.WARMUP else SetType.WORK, timestampMs = 1L + it)
        }
    )

    private fun rows(count: Int, warmups: Int = 0) =
        List(count) { OpenRow("row ${it + 10}", if (it < warmups) SetType.WARMUP else SetType.WORK, weightKg = 160.0, reps = 1) }

    private fun state(vararg logs: ExerciseLog, open: Map<Int, List<OpenRow>>, current: Int? = 1) =
        ActiveWorkoutUiState(exerciseLogs = logs.toList(), openRows = open, currentExerciseId = current)

    private fun ActiveWorkoutUiState.line(typed: Map<RowId, RowInput> = emptyMap()) = barContent(typed)?.nextLine()

    @Test
    fun `the first open row of the exercise the user is in`() {
        val state = state(log(1, 2), log(2, 0), open = mapOf(1 to rows(6), 2 to rows(3)))
        assertEquals("Next: Lift 1, set 3 of 8, 160 kg × 1", state.line())
        assertEquals("Next: Lift 2, set 1 of 3, 160 kg × 1", state.copy(currentExerciseId = 2).line())
    }

    @Test
    fun `warm-ups and the other sets have their own counts`() {
        assertEquals("Next: Lift 1, warm-up 2 of 7, 160 kg × 1", state(log(1, 1, warmups = 1), open = mapOf(1 to rows(11, warmups = 6))).line())
        assertEquals("Next: Lift 1, set 1 of 5, 160 kg × 1", state(log(1, 7, warmups = 7), open = mapOf(1 to rows(5))).line())
        // Two warm-ups and a work set are ticked, a warm-up and two work sets are left.
        assertEquals("Next: Lift 1, warm-up 3 of 3, 160 kg × 1", state(log(1, 3, warmups = 2), open = mapOf(1 to rows(3, warmups = 1))).line())
        assertEquals("Next: Lift 1, set 2 of 3, 160 kg × 1", state(log(1, 3, warmups = 2), open = mapOf(1 to rows(2))).line())
    }

    @Test
    fun `a superset goes to the exercise that is behind in the round`() {
        fun next(first: Int, second: Int) =
            (state(log(1, first, 1), log(2, second, 1), open = mapOf(1 to rows(3), 2 to rows(3))).barContent(emptyMap()) as BarContent.NextSet).row.exerciseId
        assertEquals(1, next(0, 0))
        assertEquals(2, next(1, 0))
        assertEquals(1, next(1, 1))
    }

    @Test
    fun `in a superset the warm-ups come first`() {
        val state = state(log(1, 1, 1, warmups = 1), log(2, 0, 1), open = mapOf(1 to rows(4, warmups = 2), 2 to rows(3)))
        assertEquals("Next: Lift 1, warm-up 2 of 3, 160 kg × 1", state.line())
    }

    @Test
    fun `an exercise that is done names the next one, first below and then above`() {
        val open = mapOf(1 to rows(1), 2 to emptyList(), 3 to rows(1))
        val state = state(log(1, 0), log(2, 3), log(3, 0), open = open, current = 2)
        assertEquals(BarContent.NextExercise("Lift 2", 3, "Lift 3"), state.barContent(emptyMap()))
        assertEquals(BarContent.NextExercise("Lift 2", 1, "Lift 1"), state.copy(openRows = open - 3).barContent(emptyMap()))
    }

    @Test
    fun `all done, and nothing to say`() {
        assertEquals(BarContent.AllDone, state(log(1, 3), open = emptyMap()).barContent(emptyMap()))
        assertNull(state(log(1, 0), open = emptyMap()).barContent(emptyMap()))
        assertNull(state(open = emptyMap()).barContent(emptyMap()))
    }

    @Test
    fun `what is typed counts`() {
        val state = state(log(1, 0), open = mapOf(1 to rows(1)))
        val typed = mapOf(RowId(1, "row 10") to RowInput(kg = "162.5", reps = "3", rpe = 8f, isFailure = true))
        assertEquals(RowValues(162.5, 3, 8f, true), (state.barContent(typed) as BarContent.NextSet).values)
    }

    @Test
    fun `no weight typed and none to start from`() {
        val row = OpenRow("row 0", target = TemplateSet(repsMin = 5, loadMode = TargetLoad.PERCENT, targetPercent = 80.0))
        val state = state(log(1, 0), open = mapOf(1 to listOf(row)))
        assertNull((state.barContent(emptyMap()) as BarContent.NextSet).values.kg)
        assertEquals("Next: Lift 1, set 1 of 1", state.line())
        assertEquals("Next: Lift 1, set 1 of 1, 100 kg × 5", state.line(mapOf(RowId(1, "row 0") to RowInput(kg = "100"))))
    }

    @Test
    fun `an empty or broken cell counts as the start of the row`() {
        assertEquals(RowValues(100.0, 5, null, false), rowValues(RowStart(100.0, 5), RowInput(kg = "", reps = "")))
        assertEquals("8 reps", RowValues(0.0, 8, null, false).text)
        assertEquals("101.25 kg × 1", RowValues(101.25, 1, null, false).text)
    }

    @Test
    fun `five times to pick from`() {
        assertEquals(listOf(60, 90, 120, 180, 240), restChoices(90))
        assertEquals(listOf(120, 180, 240, 300, 360), restChoices(300))
    }

    @Test
    fun `the second tap of a double tap in the bar doesn't count`() {
        assertEquals(true, isTooSoon(lastSetMs = 5_000, nowMs = 5_300))
        assertEquals(false, isTooSoon(lastSetMs = 5_000, nowMs = 6_000))
        assertEquals(false, isTooSoon(lastSetMs = 5_000, nowMs = 4_000)) // the clock was set back
        assertEquals(false, isTooSoon(lastSetMs = null, nowMs = 5_300))
    }

    @Test
    fun `the light part of the bar`() {
        assertEquals(0.5f, restFraction(120, 240))
        assertEquals(1f, restFraction(270, 240)) // after +30
        assertEquals(0f, restFraction(0, 240))
        assertEquals(1f, restFraction(90, 0)) // length not known
    }
}
