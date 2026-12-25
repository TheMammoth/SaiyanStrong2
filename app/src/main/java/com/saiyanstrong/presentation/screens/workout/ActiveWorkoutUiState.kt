package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.RepeatOf
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.RunningRest
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SkippedRest
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.model.WarmupSettings
import com.saiyanstrong.domain.model.WarmupStart
import com.saiyanstrong.domain.util.Supersets

internal const val REST_DURATION_SECONDS = 90

data class ActiveWorkoutUiState(
    /** false = the saved workout or the template is still being read. */
    val isLoaded: Boolean = false,
    val exerciseLogs: List<ExerciseLog> = emptyList(),
    val availableExercises: List<Exercise> = emptyList(),
    val exerciseUsage: Map<Int, ExerciseUsage> = emptyMap(),
    val previousPerformance: Map<Int, List<SetLog>> = emptyMap(),
    /** Exercise id → its rows that aren't ticked yet, from the top. */
    val openRows: Map<Int, List<OpenRow>> = emptyMap(),
    /** Exercise id → all sets of the template, also the ones already done. */
    val targets: Map<Int, List<TemplateSet>> = emptyMap(),
    /** Exercise id → the workout its rows come from. */
    val repeats: Map<Int, RepeatOf> = emptyMap(),
    /** Exercise id → its note in the template. */
    val templateNotes: Map<Int, String> = emptyMap(),
    /** Exercise id → the user's own note, for every exercise that has one. */
    val exerciseNotes: Map<Int, String> = emptyMap(),
    /** Exercise id → where its warm-up starts; not there = it has no warm-up sets. */
    val warmupStarts: Map<Int, WarmupStart> = emptyMap(),
    /** Exercise id → what the user picked for its warm-up before. */
    val warmupSettings: Map<Int, WarmupSettings> = emptyMap(),
    /** The exercises whose bar can be filmed: with a round plate in view. */
    val filmable: Set<Int> = emptySet(),
    // These three only follow the RestTimerController.
    /** Null = no rest is running. */
    val rest: RunningRest? = null,
    /** The rest just ended; true for a few seconds. */
    val isRestOver: Boolean = false,
    /** The rest the user just skipped, for a few seconds. */
    val skippedRest: SkippedRest? = null,
    /** The exercise the user ticked, typed in or opened last. */
    val currentExerciseId: Int? = null,
    /** The open panels, see [isOpen]. */
    val openExerciseIds: Set<Int> = emptySet(),
    val isExercisePickerVisible: Boolean = false,
    /** The exercise the picker replaces; null = it adds one. */
    val replacingExerciseId: Int? = null,
    val completedSessionId: Long? = null,
    val isThrownAway: Boolean = false,
    /** What was swiped away, filled in or ticked in the bar last, kept until the Undo bar goes away. */
    val undo: Undoable? = null,
    /** Exercise id → the style the user picked by hand; the lift's next sets in this workout get it too. */
    val pickedStyles: Map<Int, Long?> = emptyMap()
)

/** What Undo can put back where it was. */
sealed interface Undoable {
    val exerciseId: Int
}

data class DeletedSet(override val exerciseId: Int, val index: Int, val set: SetLog) : Undoable

/** A row that wasn't ticked, with what was typed in it. */
data class RemovedRow(override val exerciseId: Int, val index: Int, val row: OpenRow, val input: RowInput?) : Undoable

/** "Same as last time" was tapped: [before] = the rows as they were, [newKeys] = the rows that came with it. */
data class FilledRows(override val exerciseId: Int, val before: List<OpenRow>, val newKeys: Set<String>, val setCount: Int) : Undoable

/** Warm-up sets were added: [before] = the rows as they were, [inputs] = what was typed in those that were replaced. */
data class AddedWarmups(
    override val exerciseId: Int, val before: List<OpenRow>, val newKeys: Set<String>, val inputs: Map<String, RowInput>
) : Undoable

/** A set was ticked in the bar at the bottom, where its row may be off the screen. [setMs] = its time. */
data class TickedSet(override val exerciseId: Int, val setMs: Long, val setNumber: Int) : Undoable

internal val workoutSupersets = Supersets<ExerciseLog>({ it.supersetGroup }, { log, group -> log.copy(supersetGroup = group) })
