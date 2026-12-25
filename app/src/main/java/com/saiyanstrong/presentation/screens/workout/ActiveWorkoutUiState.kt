package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.domain.util.Supersets

internal const val REST_DURATION_SECONDS = 90

data class ActiveWorkoutUiState(
    /** false = the saved workout or the template is still being read. */
    val isLoaded: Boolean = false,
    val exerciseLogs: List<ExerciseLog> = emptyList(),
    val availableExercises: List<Exercise> = emptyList(),
    val exerciseUsage: Map<Int, ExerciseUsage> = emptyMap(),
    val previousPerformance: Map<Int, List<SetLog>> = emptyMap(),
    val pendingSetCounts: Map<Int, Int> = emptyMap(),  // exerciseId → visible pending row count
    /** Exercise id → its rows from the template still to do; they come before the other pending rows and are part of the count. */
    val plannedSets: Map<Int, List<PlannedSet>> = emptyMap(),
    /** Exercise id → all sets of the template, also the ones already done. */
    val targets: Map<Int, List<TemplateSet>> = emptyMap(),
    /** Exercise id → its note in the template. */
    val templateNotes: Map<Int, String> = emptyMap(),
    /** Exercise id → the user's own note, for every exercise that has one. */
    val exerciseNotes: Map<Int, String> = emptyMap(),
    val restTimerForExerciseId: Int? = null,
    val restTimerSecondsRemaining: Int? = null,
    /** The time of day the rest ends. */
    val restEndsMs: Long? = null,
    /** The rest just ended; true for a few seconds. */
    val isRestOver: Boolean = false,
    /** The exercise the user ticked, typed in or opened last. */
    val currentExerciseId: Int? = null,
    /** The open panels, see [isOpen]. */
    val openExerciseIds: Set<Int> = emptySet(),
    val isExercisePickerVisible: Boolean = false,
    /** The exercise the picker replaces; null = it adds one. */
    val replacingExerciseId: Int? = null,
    val completedSessionId: Long? = null,
    /** The last swiped-away set, kept until the Undo bar goes away. */
    val deletedSet: DeletedSet? = null,
    /** Exercise id → the style the user picked by hand; the lift's next sets in this workout get it too. */
    val pickedStyles: Map<Int, Long?> = emptyMap()
)

/** A set removed by swipe, so Undo can put it back where it was. */
data class DeletedSet(val exerciseId: Int, val index: Int, val set: SetLog)

internal val workoutSupersets = Supersets<ExerciseLog>({ it.supersetGroup }, { log, group -> log.copy(supersetGroup = group) })
