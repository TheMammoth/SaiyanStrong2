package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.repository.LiftStyleRepository
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.presentation.screens.barpath.BarPathResultStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.weightStepKg
import com.saiyanstrong.domain.usecase.GetExerciseMaxUseCase
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.CompleteSessionUseCase
import com.saiyanstrong.domain.usecase.GetLastSessionSetsUseCase
import com.saiyanstrong.domain.usecase.LogSetUseCase
import com.saiyanstrong.domain.usecase.ProgressLoadsUseCase
import com.saiyanstrong.util.RestTimerSoundPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ActiveWorkoutViewModel @Inject constructor(
    private val exerciseRepository: ExerciseRepository,
    private val logSetUseCase: LogSetUseCase,
    private val completeSessionUseCase: CompleteSessionUseCase,
    private val getLastSessionSetsUseCase: GetLastSessionSetsUseCase,
    private val progressLoadsUseCase: ProgressLoadsUseCase,
    private val getExerciseMaxUseCase: GetExerciseMaxUseCase,
    private val sessionRepository: SessionRepository,
    private val restTimerSoundPlayer: RestTimerSoundPlayer,
    private val barPathRepository: BarPathRepository,
    private val barPathResultStore: BarPathResultStore,
    savedStateHandle: SavedStateHandle,
    userRepository: UserRepository,
    getWorkContextUseCase: com.saiyanstrong.domain.usecase.GetWorkContextUseCase,
    liftStyleRepository: LiftStyleRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState())
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    /** Set when the workout was started from a program. */
    private val programDayId: Long? = savedStateHandle.get<Long>("programDayId")?.takeIf { it > 0 }
    private val templateId: Long = savedStateHandle["templateId"] ?: -1L
    private val sessionStartMs = System.currentTimeMillis()
    private var restTimerJob: Job? = null

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _defaultRestSeconds = MutableStateFlow(REST_DURATION_SECONDS)
    val defaultRestSeconds: StateFlow<Int> = _defaultRestSeconds.asStateFlow()

    private val _restTimerSoundsEnabled = MutableStateFlow(true)

    /** Exercise id → its styles (squat, bench, deadlift). */
    val liftStyles: StateFlow<Map<Int, List<LiftStyle>>> = liftStyleRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** The style a new set gets: the one picked by hand in this workout, else by rep count. */
    private fun styleFor(state: ActiveWorkoutUiState, exerciseId: Int, reps: Int): Long? =
        if (exerciseId in state.pickedStyles) state.pickedStyles[exerciseId]
        else LiftStyle.forReps(liftStyles.value[exerciseId].orEmpty(), reps)?.id

    /** For the kJ next to each logged set; null while loading. */
    val workContext: StateFlow<com.saiyanstrong.domain.util.WorkContext?> = getWorkContextUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Analysis id → thumbnail/PR for sets with a video analysis (recorded during this workout). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val analysisSummaries: StateFlow<Map<Long, VideoAnalysisSummary>> = _uiState
        .map { state -> state.exerciseLogs.flatMap { log -> log.sets.mapNotNull { it.analysisId } } }
        .distinctUntilChanged()
        .flatMapLatest { ids -> barPathRepository.getAnalysisSummaries(ids) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    init {
        combine(
            exerciseRepository.getAllExercises(),
            exerciseRepository.getExerciseUsage()
        ) { exercises, usage ->
            _uiState.update { it.copy(availableExercises = exercises, exerciseUsage = usage) }
        }.launchIn(viewModelScope)

        userRepository.getDefaultRestSeconds()
            .onEach { _defaultRestSeconds.value = it }
            .launchIn(viewModelScope)

        userRepository.getRestTimerSoundsEnabled()
            .onEach { _restTimerSoundsEnabled.value = it }
            .launchIn(viewModelScope)

        exerciseRepository.getExerciseNotes()
            .onEach { notes -> _uiState.update { it.copy(exerciseNotes = notes) } }
            .launchIn(viewModelScope)

        // Preload exercises when launched from the workout landing screen
        val repeatLast: Boolean = savedStateHandle["repeatLast"] ?: false
        if (templateId > 0 || repeatLast) {
            viewModelScope.launch {
                val exercises = exerciseRepository.getAllExercises().first()
                val planned = if (repeatLast) {
                    sessionRepository.getAllSessions().first().firstOrNull()
                        ?.exerciseLogs
                        ?.sortedBy { it.orderIndex }
                        ?.map { TemplateExercise(it.exercise.id, supersetGroup = it.supersetGroup) }
                        .orEmpty()
                } else {
                    progressLoadsUseCase.plannedExercises(templateId, programDayId)
                }
                planned.forEach { item ->
                    val exercise = exercises.firstOrNull { it.id == item.exerciseId } ?: return@forEach
                    val maxKg = if (item.sets.isEmpty()) null else getExerciseMaxUseCase.execute(exercise.id).first().kg
                    addExercise(exercise, planSets(item.sets, maxKg, exercise.weightStepKg), item.note, item.supersetGroup)
                }
                _uiState.update { it.copy(exerciseLogs = workoutSupersets.clean(it.exerciseLogs)) }
            }
        }

        viewModelScope.launch {
            while (true) {
                delay(1000)
                _elapsedSeconds.value = ((System.currentTimeMillis() - sessionStartMs) / 1000).toInt()
            }
        }
    }

    fun onAddExerciseClicked() {
        _uiState.update { it.copy(isExercisePickerVisible = true) }
    }

    fun onExercisePickerDismissed() {
        _uiState.update { it.copy(isExercisePickerVisible = false, replacingExerciseId = null) }
    }

    fun onExerciseSelected(exercise: Exercise) {
        val replacingId = _uiState.value.replacingExerciseId
        onExercisePickerDismissed()
        viewModelScope.launch {
            if (replacingId == null) addExercise(exercise)
            else {
                val maxKg = getExerciseMaxUseCase.execute(exercise.id).first().kg
                val previousSets = getLastSessionSetsUseCase.execute(exercise.id)
                _uiState.update { it.withReplaced(replacingId, exercise, maxKg, previousSets) }
            }
        }
    }

    fun onReplaceExercise(exerciseId: Int) {
        _uiState.update { it.copy(isExercisePickerVisible = true, replacingExerciseId = exerciseId) }
    }

    /** [by] = -1 up, 1 down; a superset moves as one. */
    fun onMoveExercise(exerciseId: Int, by: Int) = _uiState.update { state ->
        state.withOrder(exerciseId) { logs, index -> workoutSupersets.move(logs, index, by) }
    }

    fun onLinkWithNext(exerciseId: Int) = _uiState.update { it.withOrder(exerciseId, workoutSupersets::linkWithNext) }

    fun onUnlink(exerciseId: Int) = _uiState.update { it.withOrder(exerciseId, workoutSupersets::unlink) }

    fun onSaveNote(exerciseId: Int, note: String) {
        viewModelScope.launch { exerciseRepository.setExerciseNote(exerciseId, note) }
    }

    private suspend fun addExercise(
        exercise: Exercise, planned: List<PlannedSet> = emptyList(), note: String? = null, supersetGroup: Int? = null
    ) {
        // First, so the new rows can start from last time's numbers.
        val previousSets = getLastSessionSetsUseCase.execute(exercise.id)
        _uiState.update { state ->
            val alreadyAdded = state.exerciseLogs.any { it.exercise.id == exercise.id }
            val exerciseLogs = if (alreadyAdded) state.exerciseLogs else {
                state.exerciseLogs + ExerciseLog(
                    exercise = exercise,
                    sets = emptyList(),
                    orderIndex = state.exerciseLogs.size,
                    supersetGroup = supersetGroup
                )
            }
            val pending = state.pendingSetCounts.toMutableMap()
            if (!alreadyAdded) pending[exercise.id] = planned.size.coerceAtLeast(1)  // the plan, or one empty row
            state.copy(
                exerciseLogs = exerciseLogs,
                previousPerformance = state.previousPerformance + (exercise.id to previousSets),
                pendingSetCounts = pending,
                plannedSets = if (alreadyAdded || planned.isEmpty()) state.plannedSets else state.plannedSets + (exercise.id to planned),
                templateNotes = if (alreadyAdded || note == null) state.templateNotes else state.templateNotes + (exercise.id to note)
            )
        }
    }

    fun onAddSetClicked(exerciseId: Int) {
        _uiState.update { state ->
            val count = (state.pendingSetCounts[exerciseId] ?: 0) + 1
            state.copy(pendingSetCounts = state.pendingSetCounts + (exerciseId to count))
        }
    }

    /** [plannedKey] = the template row this set was logged from, if any. */
    fun onLogSet(
        exerciseId: Int, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean = false,
        setType: SetType = SetType.WORK, plannedKey: Int? = null
    ) {
        val planned = _uiState.value.plannedSets[exerciseId]?.firstOrNull { it.key == plannedKey }
        val restSeconds = planned?.target?.restSec ?: restSecondsFor(exerciseId)
        _uiState.update { state ->
            val exerciseLogs = state.exerciseLogs.map { log ->
                if (log.exercise.id != exerciseId) log
                else {
                    val setLog = logSetUseCase.execute(
                        setNumber = log.sets.size + 1,
                        weightKg = weightKg,
                        reps = reps,
                        rpe = rpe,
                        isFailure = isFailure
                    ).copy(setType = setType, styleId = styleFor(state, exerciseId, reps))
                    log.copy(sets = log.sets + setLog)
                }
            }
            val prevCount = state.pendingSetCounts[exerciseId] ?: 1
            val newCount = (prevCount - 1).coerceAtLeast(0)
            state.copy(
                exerciseLogs = exerciseLogs,
                pendingSetCounts = state.pendingSetCounts + (exerciseId to newCount),
                plannedSets = state.plannedSets.without(exerciseId, plannedKey)
                    .let { if (setType == SetType.TOP_SET) it.afterTopSet(state, exerciseId, weightKg) else it }
            )
        }
        if (_uiState.value.startsRestAfter(exerciseId)) {
            _uiState.update { it.copy(restTimerForExerciseId = exerciseId, restTimerSecondsRemaining = restSeconds) }
            startRestTimerFrom(restSeconds)
        } else onSkipRest() // straight on to the next exercise of the superset
    }

    /** Per-exercise rest override, else the user's global default. */
    fun restSecondsFor(exerciseId: Int): Int =
        _uiState.value.exerciseLogs.firstOrNull { it.exercise.id == exerciseId }
            ?.exercise?.restTimerSec
            ?: _defaultRestSeconds.value

    fun onRemoveExercise(exerciseId: Int) {
        if (_uiState.value.restTimerForExerciseId == exerciseId) restTimerJob?.cancel()
        _uiState.update { state ->
            val timerWasHere = state.restTimerForExerciseId == exerciseId
            state.copy(
                exerciseLogs = workoutSupersets.clean(state.exerciseLogs.filter { it.exercise.id != exerciseId }).numbered(),
                pendingSetCounts = state.pendingSetCounts - exerciseId,
                plannedSets = state.plannedSets - exerciseId,
                templateNotes = state.templateNotes - exerciseId,
                previousPerformance = state.previousPerformance - exerciseId,
                restTimerForExerciseId = if (timerWasHere) null else state.restTimerForExerciseId,
                restTimerSecondsRemaining = if (timerWasHere) null else state.restTimerSecondsRemaining
            )
        }
    }

    fun onSetExerciseRestTimer(exerciseId: Int, seconds: Int?) {
        viewModelScope.launch {
            exerciseRepository.setRestTimerSec(exerciseId, seconds?.coerceIn(10, 600))
        }
        _uiState.update { state ->
            state.copy(exerciseLogs = state.exerciseLogs.map { log ->
                if (log.exercise.id == exerciseId)
                    log.copy(exercise = log.exercise.copy(restTimerSec = seconds?.coerceIn(10, 600)))
                else log
            })
        }
    }

    fun onEditSet(exerciseId: Int, setIndex: Int, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {
        _uiState.update { state ->
            val exerciseLogs = state.exerciseLogs.map { log ->
                if (log.exercise.id != exerciseId) log
                else {
                    val updated = log.sets.mapIndexed { i, s ->
                        if (i == setIndex) s.copy(weightKg = weightKg, reps = reps, rpe = rpe, isFailure = isFailure, volumeKg = weightKg * reps,
                            // The automatic style follows the rep count; a hand-picked one stays.
                            styleId = if (s.styleId == styleFor(state, exerciseId, s.reps)) styleFor(state, exerciseId, reps) else s.styleId)
                        else s
                    }
                    log.copy(sets = updated)
                }
            }
            val isTopSet = exerciseLogs.firstOrNull { it.exercise.id == exerciseId }?.sets?.getOrNull(setIndex)?.setType == SetType.TOP_SET
            state.copy(
                exerciseLogs = exerciseLogs,
                plannedSets = if (isTopSet) state.plannedSets.afterTopSet(state, exerciseId, weightKg) else state.plannedSets
            )
        }
    }

    /** A set's type (warm-up / work / top set / back-off). */
    fun onSetType(exerciseId: Int, setIndex: Int, type: SetType) = updateSet(exerciseId, setIndex) { it.copy(setType = type) }

    /** Changes a set's style; the lift's next sets in this workout get it too. */
    fun onSetStyle(exerciseId: Int, setIndex: Int, styleId: Long?) {
        updateSet(exerciseId, setIndex) { it.copy(styleId = styleId) }
        _uiState.update { it.copy(pickedStyles = it.pickedStyles + (exerciseId to styleId)) }
    }

    /** "exerciseId:setIndex:analysisId:setType" — a video analysis saved for a set of this workout. */
    fun onBarPathLinked(value: String) {
        val parts = value.split(':')
        val exerciseId = parts.getOrNull(0)?.toIntOrNull() ?: return
        val setIndex = parts.getOrNull(1)?.toIntOrNull() ?: return
        val analysisId = parts.getOrNull(2)?.toLongOrNull() ?: return
        val type = SetType.fromName(parts.getOrNull(3))
        // A set keeps one analysis: drop the one it had.
        val old = _uiState.value.exerciseLogs.firstOrNull { it.exercise.id == exerciseId }?.sets?.getOrNull(setIndex)?.analysisId
        if (old != null && old != analysisId) viewModelScope.launch { barPathResultStore.delete(old) }
        updateSet(exerciseId, setIndex) { it.copy(analysisId = analysisId, setType = type) }
    }

    /** "exerciseId:setIndex:reps" — the user accepted the video's rep count. */
    fun onBarPathRepsUpdate(value: String) {
        val parts = value.split(':')
        val exerciseId = parts.getOrNull(0)?.toIntOrNull() ?: return
        val setIndex = parts.getOrNull(1)?.toIntOrNull() ?: return
        val reps = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 } ?: return
        val state = _uiState.value
        updateSet(exerciseId, setIndex) {
            val automatic = it.styleId == styleFor(state, exerciseId, it.reps)
            it.copy(reps = reps, volumeKg = it.weightKg * reps, styleId = if (automatic) styleFor(state, exerciseId, reps) else it.styleId)
        }
    }

    private fun updateSet(exerciseId: Int, setIndex: Int, change: (SetLog) -> SetLog) {
        _uiState.update { state ->
            state.copy(exerciseLogs = state.exerciseLogs.map { log ->
                if (log.exercise.id != exerciseId) log
                else log.copy(sets = log.sets.mapIndexed { i, s -> if (i == setIndex) change(s) else s })
            })
        }
    }

    /**
     * Swipe-delete: the set leaves the list at once but stays in [ActiveWorkoutUiState.deletedSet]
     * so Undo can restore it. Its video analysis (if any) is only deleted once the delete is final.
     */
    fun onDeleteSet(exerciseId: Int, setIndex: Int) {
        val removed = _uiState.value.exerciseLogs.firstOrNull { it.exercise.id == exerciseId }?.sets?.getOrNull(setIndex)
            ?: return
        onDeleteCommitted() // an earlier delete whose Undo bar was replaced is now final
        _uiState.update { state ->
            val exerciseLogs = state.exerciseLogs.map { log ->
                if (log.exercise.id != exerciseId) log
                else {
                    val newSets = log.sets.toMutableList()
                        .also { it.removeAt(setIndex) }
                        .mapIndexed { i, s -> s.copy(setNumber = i + 1) }
                    log.copy(sets = newSets)
                }
            }
            state.copy(exerciseLogs = exerciseLogs, deletedSet = DeletedSet(exerciseId, setIndex, removed))
        }
    }

    /** Undo: put the swiped set back at its old position. */
    fun onUndoDelete() {
        val deleted = _uiState.value.deletedSet ?: return
        _uiState.update { state ->
            state.copy(
                deletedSet = null,
                exerciseLogs = state.exerciseLogs.map { log ->
                    if (log.exercise.id != deleted.exerciseId) log
                    else {
                        val sets = log.sets.toMutableList()
                        sets.add(deleted.index.coerceIn(0, sets.size), deleted.set)
                        log.copy(sets = sets.mapIndexed { i, s -> s.copy(setNumber = i + 1) })
                    }
                }
            )
        }
    }

    /** The Undo bar went away without Undo: the delete is final. */
    fun onDeleteCommitted() {
        val deleted = _uiState.value.deletedSet ?: return
        _uiState.update { it.copy(deletedSet = null) }
        deleted.set.analysisId?.let { id -> viewModelScope.launch { barPathResultStore.delete(id) } }
    }

    /** Swipe on a not-yet-logged row: just one fewer row. */
    fun onRemovePendingSet(exerciseId: Int, plannedKey: Int? = null) {
        _uiState.update { state ->
            val count = ((state.pendingSetCounts[exerciseId] ?: 0) - 1).coerceAtLeast(0)
            state.copy(
                pendingSetCounts = state.pendingSetCounts + (exerciseId to count),
                plannedSets = state.plannedSets.without(exerciseId, plannedKey)
            )
        }
    }

    fun onSkipRest() {
        restTimerJob?.cancel()
        _uiState.update { it.copy(restTimerSecondsRemaining = null, restTimerForExerciseId = null) }
    }

    fun onAdjustRestTimer(deltaSec: Int) {
        val current = _uiState.value.restTimerSecondsRemaining ?: return
        startRestTimerFrom((current + deltaSec).coerceIn(10, 600))
    }

    private fun startRestTimerFrom(seconds: Int) {
        restTimerJob?.cancel()
        _uiState.update { it.copy(restTimerTotalSeconds = seconds) }
        restTimerJob = viewModelScope.launch {
            for (secondsLeft in seconds downTo 1) {
                _uiState.update { it.copy(restTimerSecondsRemaining = secondsLeft) }
                if (secondsLeft == 3) restTimerSoundPlayer.playTick(_restTimerSoundsEnabled.value)
                delay(1_000)
            }
            restTimerSoundPlayer.playGong(_restTimerSoundsEnabled.value)
            _uiState.update { it.copy(restTimerSecondsRemaining = null, restTimerForExerciseId = null) }
        }
    }

    fun onFinishWorkout() {
        val exerciseLogs = workoutSupersets.clean(_uiState.value.exerciseLogs.filter { it.sets.isNotEmpty() })
        if (exerciseLogs.isEmpty()) return
        restTimerJob?.cancel()
        _uiState.update { it.copy(restTimerSecondsRemaining = null, restTimerForExerciseId = null) }
        viewModelScope.launch {
            val session = completeSessionUseCase.execute(
                dateMs = sessionStartMs,
                durationMs = System.currentTimeMillis() - sessionStartMs,
                exerciseLogs = exerciseLogs,
                programDayId = programDayId,
                templateId = templateId.takeIf { it > 0 }
            )
            _uiState.update { it.copy(completedSessionId = session.id) }
        }
    }
}
