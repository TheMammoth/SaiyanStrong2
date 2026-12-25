package com.saiyanstrong.presentation.screens.workout

import androidx.compose.runtime.Stable
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.SetType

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
    fun onAddSetClicked(exerciseId: Int) {}
    /** [rowKey] = the row it was ticked in, [plannedKey] = that row's key in the template, if it has one. */
    fun onLogSet(
        exerciseId: Int, rowKey: String, plannedKey: Int?, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean, setType: SetType
    ) {}
    fun onEditSet(exerciseId: Int, setIndex: Int, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {}
    fun onSetType(exerciseId: Int, setIndex: Int, type: SetType) {}
    fun onSetStyle(exerciseId: Int, setIndex: Int, styleId: Long?) {}
    fun onDeleteSet(exerciseId: Int, setIndex: Int) {}
    fun onUndoDelete() {}
    fun onDeleteCommitted() {}
    fun onRemovePendingSet(exerciseId: Int, rowKey: String, plannedKey: Int?) {}
    fun onRemoveExercise(exerciseId: Int) {}
    fun onReplaceExercise(exerciseId: Int) {}
    /** [by] = -1 up, 1 down; a superset moves as one. */
    fun onMoveExercise(exerciseId: Int, by: Int) {}
    fun onLinkWithNext(exerciseId: Int) {}
    fun onUnlink(exerciseId: Int) {}
    fun onSaveNote(exerciseId: Int, note: String) {}
    fun onSetExerciseRestTimer(exerciseId: Int, seconds: Int?) {}
    fun onSkipRest() {}
    fun onAdjustRestTimer(deltaSec: Int) {}
    fun onFinishWorkout() {}
}

internal object NoActions : WorkoutActions
