package com.saiyanstrong.presentation.screens.workout

import androidx.compose.runtime.Stable
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.WarmupSet
import com.saiyanstrong.domain.model.WarmupSettings

/** What can be done in a running workout. The view model does it; a preview uses [NoActions]. */
@Stable
interface WorkoutActions {
    fun onAddExerciseClicked() {}
    fun onExerciseSelected(exercise: Exercise) {}
    fun onExercisePickerDismissed() {}
    /** A tap on a closed exercise. */
    fun onOpenExercise(exerciseId: Int) {}
    /** A kg or reps cell of the exercise has the cursor. */
    fun onTyping(exerciseId: Int) {}
    /** New numbers in the cells of a ticked set; null = they show what is saved. Saved by [onStopTyping]. */
    fun onTypeSet(exerciseId: Int, setMs: Long, typed: TypedNumbers?) {}
    /** A cell was left, or the app goes to the background: everything typed is saved now. */
    fun onStopTyping() {}
    fun onAddSetClicked(exerciseId: Int) {}
    /** One row for every set of last time. */
    fun onSameAsLastTime(exerciseId: Int) {}
    /** Puts [warmups] above the work sets, in the place of those not ticked yet. [settings] = save them for the next time; null = don't. */
    fun onAddWarmups(exerciseId: Int, warmups: List<WarmupSet>, restSec: Int, settings: WarmupSettings?) {}
    /** [rowKey] = the row it was ticked in. */
    fun onLogSet(exerciseId: Int, rowKey: String, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {}
    /** The same from the bar at the bottom, with Undo for a few seconds. */
    fun onTickInBar(exerciseId: Int, rowKey: String, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {}
    /** The set is an open row again. [setMs] = its time, [weightKg] and [reps] = what its cells show. */
    fun onUntickSet(exerciseId: Int, setMs: Long, weightKg: Double, reps: Int) {}
    fun onEditSet(exerciseId: Int, setIndex: Int, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {}
    fun onSetType(exerciseId: Int, setIndex: Int, type: SetType) {}
    fun onSetStyle(exerciseId: Int, setIndex: Int, styleId: Long?) {}
    fun onDeleteSet(exerciseId: Int, setIndex: Int) {}
    fun onRemoveRow(exerciseId: Int, rowKey: String) {}
    fun onRowType(exerciseId: Int, rowKey: String, type: SetType) {}
    fun onRowStyle(exerciseId: Int, rowKey: String, styleId: Long?) {}
    fun onUndo() {}
    /** The Undo bar went away by itself. */
    fun onUndoGone() {}
    fun onRemoveExercise(exerciseId: Int) {}
    fun onReplaceExercise(exerciseId: Int) {}
    /** [by] = -1 up, 1 down; a superset moves as one. */
    fun onMoveExercise(exerciseId: Int, by: Int) {}
    fun onLinkWithNext(exerciseId: Int) {}
    fun onUnlink(exerciseId: Int) {}
    fun onSaveNote(exerciseId: Int, note: String) {}
    fun onSetExerciseRestTimer(exerciseId: Int, seconds: Int?) {}
    /** The rest after one set: [rowKey] = an open row, null = the last ticked set. */
    fun onSetRest(exerciseId: Int, rowKey: String?, seconds: Int) {}
    /** The rest after all sets of the exercise, also those with their own time. */
    fun onSetRestForAll(exerciseId: Int, seconds: Int) {}
    fun onStartRest(exerciseId: Int, seconds: Int) {}
    fun onSkipRest() {}
    fun onUndoSkipRest() {}
    fun onAdjustRestTimer(deltaSec: Int) {}
    fun onFinishWorkout() {}
    /** Empty = the automatic name again. */
    fun onRename(title: String) {}
    fun onSaveWorkoutNote(note: String) {}
    fun onPickStart(startMs: Long) {}
    /** Only after the user said yes: the workout and its videos are gone. */
    fun onThrowAway() {}
}

internal object NoActions : WorkoutActions
