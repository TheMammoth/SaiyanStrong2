package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.LiftStyleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Another exercise for an analysed video. The track and its numbers stay, only what they are compared with changes. */
internal class BarPathLiftChanger(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val exerciseRepository: ExerciseRepository,
    private val liftStyleRepository: LiftStyleRepository,
    private val trackingRunner: BarPathTrackingRunner,
    private val analyzer: BarPathAnalyzer,
) {
    private val _uiState = session.uiState

    /** The name and the styles of the lift of a video without a set. */
    fun load() {
        scope.launch { loadNameAndStyles() }
    }

    fun onPicked(exercise: Exercise) {
        val state = _uiState.value
        if (exercise.id == session.exerciseId || state.isChangingLift || !session.isStandalone || state.isSaved) return
        changeUnsaved(exercise)
    }

    fun onDismissNotice() {
        _uiState.update { it.copy(liftNotice = null) }
    }

    /** Weight, RPE, set type, the plate and the track stay; the style is picked by the number of reps again. */
    private fun changeUnsaved(exercise: Exercise) {
        session.changeLift(exercise.id)
        trackingRunner.onLiftChanged(session.changedLift)
        _uiState.update {
            it.copy(
                isChangingLift = true, liftNotice = null, liftName = exercise.name, liftStyles = emptyList(), styleChoice = session.routeStyleId
            )
        }
        scope.launch {
            try {
                // The styles first: the usual range of motion and "vs last time" depend on them.
                loadNameAndStyles()
                if (_uiState.value.step == CaptureStep.RESULTS) {
                    analyzer.onExerciseChanged()
                    _uiState.update { it.copy(liftNotice = "Changed to ${exercise.name}") }
                }
            } finally {
                _uiState.update { it.copy(isChangingLift = false) }
            }
        }
    }

    private suspend fun loadNameAndStyles() {
        val exerciseId = session.exerciseId
        val name = exerciseRepository.getExerciseById(exerciseId).first()?.name
        val styles = liftStyleRepository.getAll().first()[exerciseId].orEmpty().filter { !it.archived || it.id == session.routeStyleId }
        if (exerciseId == session.exerciseId) _uiState.update { it.copy(liftName = name, liftStyles = styles) }
    }
}
