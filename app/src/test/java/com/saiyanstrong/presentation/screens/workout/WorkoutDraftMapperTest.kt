package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.TemplateSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutDraftMapperTest {

    private val exercises = (1..3).associateWith { Exercise(it, "Exercise $it", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "") }
    private val previous = mapOf(1 to listOf(SetLog(setNumber = 1, weightKg = 90.0, reps = 5)), 2 to emptyList(), 3 to emptyList())
    private val start = WorkoutStart(startedMs = 1_000, pausedMs = 5, templateId = 7, programDayId = 8)

    /** A template exercise with one of two sets done, a superset partner, and an exercise without a plan. */
    private fun running(): ActiveWorkoutUiState {
        val plan = planSets(List(2) { TemplateSet(repsMin = 5) }, maxKg = null, stepKg = 2.5)
        return ActiveWorkoutUiState()
            .withAdded(exercises.getValue(1), plan, "Slow", 1, previous.getValue(1))
            .withAdded(exercises.getValue(2), emptyList(), null, 1, emptyList())
            .withAdded(exercises.getValue(3), emptyList(), null, null, emptyList())
            .withSets(1) { listOf(SetLog(setNumber = 1, weightKg = 100.0, reps = 5, timestampMs = 2_000)) }
            .withoutRow(1, plannedKey = 0)
            .copy(pickedStyles = mapOf(1 to null, 2 to 4L))
    }

    private val typed = mapOf(
        RowId(1, "plan 1") to RowInput(kg = "102.5"), RowId(2, "row 0") to RowInput(reps = "8", isFailure = true), RowId(2, "row 1") to RowInput(rpe = 9f)
    )

    @Test
    fun `a workout comes back as it was`() {
        val state = running()
        val draft = state.toDraft(start, typed)
        assertEquals(state, ActiveWorkoutUiState().withDraft(draft, exercises, previous))
        assertEquals(typed, draft.typedRows())
        assertEquals(start, draft.start)
    }

    @Test
    fun `saving what came back changes nothing`() {
        val draft = running().toDraft(start, typed)
        val again = ActiveWorkoutUiState().withDraft(draft, exercises, previous).toDraft(draft.start, draft.typedRows())
        assertEquals(draft, again)
    }

    @Test
    fun `the rest is saved with its end`() {
        val draft = running().copy(restTimerForExerciseId = 1, restEndsMs = 9_000).toDraft(start, emptyMap())
        assertEquals(1, draft.rest?.exerciseId)
        assertEquals(9_000L, draft.rest?.endsMs)
        assertNull(running().toDraft(start, emptyMap()).rest)
    }

    @Test
    fun `opening an exercise or a passing second isn't a change, typing is`() {
        val state = running()
        val untouched = state.toDraft(start, emptyMap())
        assertEquals(untouched, state.withOpened(3).copy(restTimerSecondsRemaining = 4).toDraft(start, emptyMap()))
        assertNotEquals(untouched, state.toDraft(start, typed))
    }

    @Test
    fun `long breaks don't count in the duration`() = assertEquals(2_995L, start.durationMs(nowMs = 4_000))
}
