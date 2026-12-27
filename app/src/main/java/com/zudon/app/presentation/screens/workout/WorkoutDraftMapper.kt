package com.zudon.app.presentation.screens.workout

import com.zudon.app.domain.model.DraftExercise
import com.zudon.app.domain.model.DraftRest
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.RowInput
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkoutDraft
import com.zudon.app.domain.util.automaticName

/** What belongs to the workout as a whole, not to one of its exercises. */
data class WorkoutStart(
    /** The app knows the workout by it; what the user sees is [startMs]. */
    val startedMs: Long,
    val pausedMs: Long = 0,
    /** null = not from a template. */
    val templateId: Long? = null,
    /** Set when the workout was started from a program. */
    val programDayId: Long? = null,
    /** Typed by the user; empty = [planName], or "Evening workout". */
    val title: String = "",
    val note: String = "",
    /** The name of the template, the program day or the workout it repeats. */
    val planName: String = "",
    /** null = the user didn't pick another start. */
    val pickedStartMs: Long? = null,
    val lastBreakMs: Long? = null
) {
    val startMs: Long get() = pickedStartMs ?: startedMs
    val name: String get() = title.ifBlank { planName }.ifBlank { automaticName(startMs) }

    /** Without the long breaks, unless they were before the start. */
    fun durationMs(nowMs: Long): Long {
        val pauseMs = if (lastBreakMs != null && lastBreakMs < startMs) 0 else pausedMs
        return (nowMs - startMs - pauseMs).coerceAtLeast(0)
    }
}

internal val WorkoutDraft.start: WorkoutStart get() = 
    WorkoutStart(startedMs, pausedMs, templateId, programDayId, title, note, planName, pickedStartMs, lastBreakMs)

/** The time the workout shows when it's opened at [nowMs]: a long break that goes on now doesn't count either. */
internal fun WorkoutDraft.elapsedMs(nowMs: Long): Long = resumedAt(nowMs).start.durationMs(nowMs)

internal fun ActiveWorkoutUiState.toDraft(start: WorkoutStart, typed: Map<RowId, RowInput>): WorkoutDraft = WorkoutDraft(
    startedMs = start.startedMs, pausedMs = start.pausedMs, templateId = start.templateId, programDayId = start.programDayId,
    title = start.title, note = start.note, planName = start.planName,
    pickedStartMs = start.pickedStartMs, lastBreakMs = start.lastBreakMs,
    exercises = exerciseLogs.map { log ->
        val id = log.exercise.id
        DraftExercise(
            exerciseId = id, sets = log.sets, supersetGroup = log.supersetGroup, rows = rowsOf(id),
            targets = targets[id], templateNote = templateNotes[id], repeatOf = repeats[id],
            typed = typed.filterKeys { it.exerciseId == id }.mapKeys { it.key.key }
        )
    },
    pickedStyles = pickedStyles,
    rest = rest?.let { DraftRest(it.exerciseId, it.endsMs, it.setMs, it.totalSec, barContent(typed)?.nextLine()) }
)

/** The saved workout on the screen again. [exercises] has all of its exercises. The rest is started by the caller. */
internal fun ActiveWorkoutUiState.withDraft(
    draft: WorkoutDraft, exercises: Map<Int, Exercise>, previousSets: Map<Int, List<SetLog>>
): ActiveWorkoutUiState = copy(
    exerciseLogs = draft.exercises.mapIndexed { index, saved ->
        ExerciseLog(exercise = exercises.getValue(saved.exerciseId), sets = saved.sets, orderIndex = index, supersetGroup = saved.supersetGroup)
    },
    previousPerformance = previousSets,
    openRows = draft.exercises.associate { it.exerciseId to it.currentRows },
    targets = draft.valuesOf { it.targets },
    templateNotes = draft.valuesOf { it.templateNote },
    repeats = draft.valuesOf { it.repeatOf },
    pickedStyles = draft.pickedStyles
)

internal fun WorkoutDraft.typedRows(): Map<RowId, RowInput> = exercises
    .flatMap { saved -> saved.typed.map { (key, input) -> RowId(saved.exerciseId, key) to input.copy(setType = null) } }
    .filter { (_, input) -> input != RowInput() }.toMap()

private fun <T : Any> WorkoutDraft.valuesOf(value: (DraftExercise) -> T?): Map<Int, T> =
    exercises.mapNotNull { saved -> value(saved)?.let { saved.exerciseId to it } }.toMap()
