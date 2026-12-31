package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.repository.LiftStyleRepository
import com.zudon.app.domain.usecase.ChangeSetExerciseUseCase
import com.zudon.app.domain.usecase.ChangedExercise
import com.zudon.app.domain.util.isBarInFront
import kotlinx.coroutines.CancellationException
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
    private val saver: BarPathResultSaver,
    private val changeSetExerciseUseCase: ChangeSetExerciseUseCase,
    private val videoMeasurer: VideoMeasurer,
    private val platePicker: BarPathPlatePicker,
    private val body: BodyPointPicker,
) {
    private val _uiState = session.uiState

    /** The name and the styles of the lift of a video without a set. */
    fun load() {
        scope.launch { loadNameAndStyles() }
    }

    fun onPicked(exercise: Exercise) {
        val state = _uiState.value
        if (exercise.id == session.exerciseId || state.isChangingLift || state.isInRunningWorkout) return
        when {
            state.isReopened -> askOrMove(exercise)
            session.isStandalone && !state.isSaved -> changeUnsaved(exercise)
        }
    }

    fun onAnswer(allSets: Boolean) {
        val question = _uiState.value.liftQuestion ?: return
        _uiState.update { it.copy(liftQuestion = null, isChangingLift = true) }
        scope.launch { move(question.exercise, allSets) }
    }

    fun onDismissQuestion() {
        _uiState.update { it.copy(liftQuestion = null) }
    }

    private fun askOrMove(exercise: Exercise) {
        val oldName = _uiState.value.liftName ?: "this exercise"
        _uiState.update { it.copy(isChangingLift = true, liftNotice = null) }
        scope.launch {
            val setCount = runCatching { session.openedSetId?.let { changeSetExerciseUseCase.countSameExercise(it) } ?: 1 }.getOrDefault(0)
            when {
                setCount == 0 -> onFailed()
                setCount == 1 -> move(exercise, allSets = false)
                else -> _uiState.update { it.copy(isChangingLift = false, liftQuestion = LiftQuestion(exercise, oldName, setCount)) }
            }
        }
    }

    /** The saved set and its video. When it fails, everything is as it was. */
    private suspend fun move(exercise: Exercise, allSets: Boolean) {
        val oldName = _uiState.value.liftName ?: "the old exercise"
        val setId = session.openedSetId
        val changed = try {
            if (setId == null) changeSetExerciseUseCase.executeWithoutSet(session.savedAnalysisId, exercise.id, videoMeasurer::measure)
            else changeSetExerciseUseCase.execute(setId, exercise.id, allSets, videoMeasurer::measure)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            null
        }
        if (changed == null) {
            onFailed()
            return
        }
        try {
            session.exerciseId = exercise.id
            saver.readOpenedSet()
            _uiState.update { it.copy(liftName = exercise.name, isBarInFront = isBarInFront(exercise.id), isPr = changed.prKind != null, prKind = changed.prKind) }
            analyzer.onExerciseChanged()
        } finally {
            _uiState.update { it.copy(isChangingLift = false, liftNotice = movedText(changed, oldName, exercise.name)) }
        }
    }

    private fun onFailed() {
        _uiState.update { it.copy(isChangingLift = false, liftNotice = "Couldn't change the exercise. Nothing was changed. Try again.") }
    }

    fun onDismissNotice() {
        _uiState.update { it.copy(liftNotice = null) }
    }

    /** Weight, RPE, set type, the plate and the track stay; the style is picked by the number of reps again.
     * Between a plate, a dip and a pull-up the taps mean something else: they start over. */
    private fun changeUnsaved(exercise: Exercise) {
        session.changeLift(exercise.id)
        trackingRunner.onLiftChanged(session.changedLift)
        _uiState.update {
            it.copy(
                isChangingLift = true, liftNotice = null, liftName = exercise.name, isBarInFront = isBarInFront(exercise.id), liftStyles = emptyList(), styleChoice = session.routeStyleId
            )
        }
        scope.launch {
            try {
                // The styles first: the usual range of motion and "vs last time" depend on them.
                loadNameAndStyles()
                val kind = body.kindOf(exercise.id)
                val isOther = isOtherTrack(_uiState.value.filmKind, kind)
                if (isOther) {
                    val straightArms = _uiState.value.bodyTaps.takeIf { kind.isBody }
                    trackingRunner.clear()
                    trackingRunner.onLiftChanged(session.changedLift)
                    platePicker.reset()
                    body.reset()
                    _uiState.update { it.startedOver(kind, straightArms) }
                }
                body.load()
                if (!isOther && _uiState.value.step == CaptureStep.RESULTS) {
                    // The other dip or pull-up can have another grip width; a plate stays the same.
                    if (kind.isBody) body.onConfirm() else analyzer.onExerciseChanged()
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

/** "Moved to Bench Press (Barbell)" */
internal fun movedText(changed: ChangedExercise, oldName: String, newName: String): String =
    (if (changed.movedSets > 1) "${changed.movedSets} sets moved to $newName" else "Moved to $newName") +
        changed.extraKgIn?.let { ". \"$it\" may have added kg to $oldName, check it there." }.orEmpty()
