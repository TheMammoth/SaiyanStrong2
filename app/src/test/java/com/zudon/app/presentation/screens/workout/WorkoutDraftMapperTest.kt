package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.DraftExercise
import com.zudon.app.domain.model.DraftPlannedRow
import com.zudon.app.domain.model.DraftRest
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.PickedStyle
import com.zudon.app.domain.model.RowInput
import com.zudon.app.domain.model.RunningRest
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TemplateSet
import com.zudon.app.domain.model.WorkoutDraft
import com.zudon.app.domain.util.automaticName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutDraftMapperTest {

    private val exercises = (1..3).associateWith { Exercise(it, "Exercise $it", ExerciseCategory.SQUAT, emptyList(), emptyList(), "", "") }
    private val previous = mapOf(1 to listOf(SetLog(setNumber = 1, weightKg = 90.0, reps = 5)), 2 to emptyList(), 3 to emptyList())
    private val start = WorkoutStart(
        startedMs = 1_000, pausedMs = 5, templateId = 7, programDayId = 8, title = "Heavy day", note = "Slept badly", planName = "Day 1"
    )

    /** A template exercise with one of two sets done, a superset partner, and an exercise without a plan. */
    private fun running(): ActiveWorkoutUiState {
        val plan = planRows(List(2) { TemplateSet(repsMin = 5) }, maxKg = null, stepKg = 2.5)
        return ActiveWorkoutUiState()
            .withAdded(exercises.getValue(1), plan, "Slow", 1, previous.getValue(1))
            .withAdded(exercises.getValue(2), emptyList(), null, 1, emptyList())
            .withAdded(exercises.getValue(3), emptyList(), null, null, emptyList())
            .let { it.withTicked(1, it.rowsOf(1).first(), SetLog(setNumber = 1, weightKg = 100.0, reps = 5, timestampMs = 2_000)) }
            .withRow(1, "row 1") { it.copy(restSec = 300) }
            .withRow(2, "row 0") { it.copy(setType = SetType.WARMUP, style = PickedStyle(null), analysisId = 12) }
            .copy(pickedStyles = mapOf(1 to null, 2 to 4L))
    }

    private val typed = mapOf(
        RowId(1, "row 1") to RowInput(kg = "102.5"), RowId(2, "row 0") to RowInput(reps = "8", isFailure = true), RowId(2, "row 1") to RowInput(rpe = 9f)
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
        val draft = running().copy(rest = RunningRest(1, 9_000, setMs = 2_000, totalSec = 240), currentExerciseId = 1).toDraft(start, emptyMap())
        assertEquals(DraftRest(1, 9_000, 2_000, totalSec = 240, next = "Next: Exercise 2, warm-up 1 of 1, 60 kg × 5"), draft.rest)
        assertNull(running().toDraft(start, emptyMap()).rest)
    }

    @Test
    fun `opening an exercise or the end of a rest isn't a change, typing is`() {
        val state = running()
        val untouched = state.toDraft(start, emptyMap())
        assertEquals(untouched, state.withOpened(3).copy(isRestOver = true).toDraft(start, emptyMap()))
        assertNotEquals(untouched, state.toDraft(start, typed))
    }

    @Test
    fun `the video of an unticked set belongs to the workout`() = assertEquals(listOf(12L), running().toDraft(start, emptyMap()).analysisIds)

    @Test
    fun `a workout of v0-128-0 opens with its rows, and saves in the new form`() {
        val target = TemplateSet(SetType.TOP_SET, 3, restSec = 240)
        val old = WorkoutDraft(
            startedMs = 1_000, rest = DraftRest(1, 9_000),
            exercises = listOf(
                DraftExercise(
                    exerciseId = 1, sets = listOf(SetLog(setNumber = 1, weightKg = 100.0, reps = 5, timestampMs = 2_000)), openRows = 3,
                    targets = listOf(target, target), plannedRows = listOf(DraftPlannedRow(1, target, 200.0, 220.0)),
                    typed = mapOf("plan 1" to RowInput(kg = "205"), "row 0" to RowInput(setType = SetType.WARMUP), "row 1" to RowInput(reps = "8", setType = SetType.DROP))
                ),
                DraftExercise(exerciseId = 2, openRows = 1)
            )
        )
        val state = ActiveWorkoutUiState().withDraft(old, exercises, previous)
        assertEquals(
            listOf(
                OpenRow("plan 1", SetType.TOP_SET, target, 200.0, maxKg = 220.0, restSec = 240),
                OpenRow("row 0", SetType.WARMUP), OpenRow("row 1", SetType.DROP)
            ), state.rowsOf(1)
        )
        assertEquals(listOf(OpenRow("row 0")), state.rowsOf(2))
        assertEquals("row 2", state.nextRowKey(1))
        assertEquals(mapOf(RowId(1, "plan 1") to RowInput(kg = "205"), RowId(1, "row 1") to RowInput(reps = "8")), old.typedRows())

        val saved = state.toDraft(old.start, old.typedRows())
        assertEquals(state, ActiveWorkoutUiState().withDraft(saved, exercises, previous))
        // Its set doesn't know its row, but it can be unticked all the same.
        val unticked = state.withUnticked(1, setMs = 2_000, rowKey = state.nextRowKey(1), style = null)
        assertEquals(listOf("row 2", "plan 1", "row 0", "row 1"), unticked.rowsOf(1).map { it.key })
    }

    @Test
    fun `your own name wins, then the plan's, then the time of day`() {
        assertEquals("Heavy day", start.name)
        assertEquals("Day 1", start.copy(title = "").name)
        assertEquals(automaticName(1_000), start.copy(title = "", planName = "").name)
        // The automatic one isn't saved.
        assertEquals("", running().toDraft(start.copy(title = "", planName = ""), emptyMap()).name)
    }

    @Test
    fun `a picked start is saved and doesn't change what the app knows the workout by`() {
        val moved = start.copy(pickedStartMs = 400, lastBreakMs = 700)
        val draft = running().toDraft(moved, emptyMap())
        assertEquals(moved, draft.start)
        assertEquals(1_000L, draft.startedMs)
        assertEquals(400L, draft.startMs)
        assertNotEquals(running().toDraft(start, emptyMap()), draft)
    }

    @Test
    fun `a break counts only when it was after the start`() {
        val opened = WorkoutStart(startedMs = 1_000, pausedMs = 8_000, lastBreakMs = 1_500)
        assertEquals(1_000L, opened.durationMs(nowMs = 10_000))
        assertEquals(1_500L, opened.copy(pickedStartMs = 500).durationMs(nowMs = 10_000))
        assertEquals(600L, opened.copy(pickedStartMs = 9_400).durationMs(nowMs = 10_000))
        // A file of v0.132.0 doesn't know when the break was.
        assertEquals(0L, opened.copy(pickedStartMs = 9_400, lastBreakMs = null).durationMs(nowMs = 10_000))
    }

    @Test
    fun `long breaks don't count in the duration`() = assertEquals(2_995L, start.durationMs(nowMs = 4_000))

    @Test
    fun `a very long name leaves room for the sets`() {
        assertEquals("Afternoon workout, 1 set", barTitle("Afternoon workout", "1 set"))
        assertEquals("Day 1, no sets yet", barTitle("Day 1", "No sets yet"))
        assertEquals("a".repeat(40) + "…, 12 sets", barTitle("a".repeat(60), "12 sets"))
    }

    @Test
    fun `the bar outside the workout shows the time the workout shows when it's opened`() {
        val draft = WorkoutDraft(startedMs = 1_000, savedMs = 61_000)
        assertEquals(90_000L, draft.elapsedMs(nowMs = 91_000))
        // The app was closed overnight: the time stands where the last change was.
        val morningMs = 61_000 + WorkoutDraft.LONG_BREAK_MS + 5_000
        assertEquals(60_000L, draft.elapsedMs(morningMs))
        assertEquals(draft.resumedAt(morningMs).start.durationMs(morningMs), draft.elapsedMs(morningMs))
        assertEquals(30_000L, draft.copy(pickedStartMs = 61_000).elapsedMs(nowMs = 91_000))
    }
}
