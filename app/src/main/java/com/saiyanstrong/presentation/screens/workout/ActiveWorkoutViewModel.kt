package com.saiyanstrong.presentation.screens.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.model.weightStepKg
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.LiftStyleRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.domain.usecase.FinishWorkoutUseCase
import com.saiyanstrong.domain.usecase.GetExerciseMaxUseCase
import com.saiyanstrong.domain.usecase.GetLastSessionSetsUseCase
import com.saiyanstrong.domain.usecase.GetWorkContextUseCase
import com.saiyanstrong.domain.usecase.LoadRunningWorkoutUseCase
import com.saiyanstrong.domain.usecase.LogSetUseCase
import com.saiyanstrong.domain.usecase.ProgressLoadsUseCase
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.presentation.screens.barpath.BarPathResultStore
import com.saiyanstrong.util.RestTimerSoundPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ActiveWorkoutViewModel @Inject constructor(
    private val exerciseRepository: ExerciseRepository,
    private val logSetUseCase: LogSetUseCase,
    private val finishWorkoutUseCase: FinishWorkoutUseCase,
    private val loadRunningWorkoutUseCase: LoadRunningWorkoutUseCase,
    private val getLastSessionSetsUseCase: GetLastSessionSetsUseCase,
    private val progressLoadsUseCase: ProgressLoadsUseCase,
    private val getExerciseMaxUseCase: GetExerciseMaxUseCase,
    private val sessionRepository: SessionRepository,
    private val workoutDraftRepository: WorkoutDraftRepository,
    private val restTimerSoundPlayer: RestTimerSoundPlayer,
    private val barPathRepository: BarPathRepository,
    private val barPathResultStore: BarPathResultStore,
    private val savedStateHandle: SavedStateHandle,
    userRepository: UserRepository,
    getWorkContextUseCase: GetWorkContextUseCase,
    liftStyleRepository: LiftStyleRepository
) : ViewModel(), WorkoutActions {

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState())
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    private val _start = MutableStateFlow(
        WorkoutStart(System.currentTimeMillis(), templateId = idArgument("templateId"), programDayId = idArgument("programDayId"))
    )
    val start: StateFlow<WorkoutStart> = _start.asStateFlow()

    /** What is typed in the rows that aren't ticked yet. */
    val rowInputs = RowInputs()

    /** Done once the saved workout or the template is on the screen. */
    private val loaded = CompletableDeferred<Unit>()
    private var isFinishing = false

    private val restTimer = RestTimer(viewModelScope, onSecond = ::onRestSecond, onEnd = ::onRestEnd)
    private var restOverJob: Job? = null

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _defaultRestSeconds = MutableStateFlow(REST_DURATION_SECONDS)
    val defaultRestSeconds: StateFlow<Int> = _defaultRestSeconds.asStateFlow()

    private val restTimerSoundsEnabled = MutableStateFlow(true)

    /** Exercise id → its styles (squat, bench, deadlift). */
    val liftStyles: StateFlow<Map<Int, List<LiftStyle>>> = liftStyleRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** For the kJ next to each logged set; null while loading. */
    val workContext: StateFlow<WorkContext?> = getWorkContextUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Analysis id → thumbnail/PR for sets with a video analysis (recorded during this workout). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val analysisSummaries: StateFlow<Map<Long, VideoAnalysisSummary>> = _uiState
        .map { state -> state.exerciseLogs.flatMap { log -> log.sets.mapNotNull { it.analysisId } } }
        .distinctUntilChanged()
        .flatMapLatest { ids -> barPathRepository.getAnalysisSummaries(ids) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    init {
        combine(exerciseRepository.getAllExercises(), exerciseRepository.getExerciseUsage()) { exercises, usage ->
            _uiState.update { it.copy(availableExercises = exercises, exerciseUsage = usage) }
        }.launchIn(viewModelScope)
        userRepository.getDefaultRestSeconds().onEach { _defaultRestSeconds.value = it }.launchIn(viewModelScope)
        userRepository.getRestTimerSoundsEnabled().onEach { restTimerSoundsEnabled.value = it }.launchIn(viewModelScope)
        exerciseRepository.getExerciseNotes()
            .onEach { notes -> _uiState.update { it.copy(exerciseNotes = notes) } }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            // An unfinished workout always comes first; the app asks before another one is started.
            val saved = loadRunningWorkoutUseCase.execute()?.resumedAt(System.currentTimeMillis())
            workoutDraftRepository.takeOver(this@ActiveWorkoutViewModel)
            if (saved != null) restore(saved) else preload()
            _uiState.update { it.withFirstOpen().copy(isLoaded = true) }
            loaded.complete(Unit)
            // A workout nobody touched isn't worth a file: it can be started again the same way.
            keepSaved(untouched = if (saved == null) _uiState.value.toDraft(_start.value, rowInputs.all.value) else null)
        }
        viewModelScope.launch {
            while (true) {
                _elapsedSeconds.value = (_start.value.durationMs(System.currentTimeMillis()) / 1000).toInt()
                delay(1000)
            }
        }
    }

    private fun idArgument(name: String): Long? = savedStateHandle.get<Long>(name)?.takeIf { it > 0 }

    private suspend fun restore(draft: WorkoutDraft) {
        val ids = draft.exercises.map { it.exerciseId }
        // Waits for the app's exercise list, which is filled in the background after an install.
        val exercises = exerciseRepository.getAllExercises().map { list -> list.associateBy { it.id } }.first { it.keys.containsAll(ids) }
        val previousSets = ids.associateWith { getLastSessionSetsUseCase.execute(it) }
        _start.value = draft.start
        rowInputs.setAll(draft.typedRows())
        _uiState.update { it.withDraft(draft, exercises, previousSets) }
        draft.rest?.takeIf { it.endsMs > System.currentTimeMillis() }?.let { startRest(it.exerciseId, it.endsMs) }
    }

    /** The exercises of the template, the program's day or the last workout. */
    private suspend fun preload() {
        val templateId = _start.value.templateId
        val planned = when {
            savedStateHandle.get<Boolean>("repeatLast") == true ->
                sessionRepository.getAllSessions().first().firstOrNull()?.exerciseLogs?.sortedBy { it.orderIndex }
                    ?.map { TemplateExercise(it.exercise.id, supersetGroup = it.supersetGroup) }.orEmpty()
            templateId != null -> progressLoadsUseCase.plannedExercises(templateId, _start.value.programDayId)
            else -> return
        }
        val exercises = exerciseRepository.getAllExercises().first().associateBy { it.id }
        planned.forEach { item ->
            val exercise = exercises[item.exerciseId] ?: return@forEach
            val maxKg = if (item.sets.isEmpty()) null else getExerciseMaxUseCase.execute(exercise.id).first().kg
            addExercise(exercise, planSets(item.sets, maxKg, exercise.weightStepKg), item.note, item.supersetGroup)
        }
        _uiState.update { it.copy(exerciseLogs = workoutSupersets.clean(it.exerciseLogs)) }
    }

    /** Writes every change to the file, typed numbers half a second after the last key. */
    @OptIn(FlowPreview::class)
    private suspend fun keepSaved(untouched: WorkoutDraft?) {
        val typed = rowInputs.all.debounce(TYPING_PAUSE_MS).onStart { emit(rowInputs.all.value) }
        combine(_uiState, typed) { state, rows -> state.toDraft(_start.value, rows) }
            .distinctUntilChanged()
            .dropWhile { it == untouched }
            .conflate()
            .collect { workoutDraftRepository.save(this, it) }
    }

    private suspend fun addExercise(
        exercise: Exercise, planned: List<PlannedSet> = emptyList(), note: String? = null, supersetGroup: Int? = null
    ) {
        // First, so the new rows can start from last time's numbers.
        val previousSets = getLastSessionSetsUseCase.execute(exercise.id)
        _uiState.update { it.withAdded(exercise, planned, note, supersetGroup, previousSets) }
    }

    override fun onAddExerciseClicked() = _uiState.update { it.copy(isExercisePickerVisible = true) }

    override fun onExercisePickerDismissed() = _uiState.update { it.copy(isExercisePickerVisible = false, replacingExerciseId = null) }

    override fun onReplaceExercise(exerciseId: Int) =
        _uiState.update { it.copy(isExercisePickerVisible = true, replacingExerciseId = exerciseId) }

    override fun onExerciseSelected(exercise: Exercise) {
        val replacingId = _uiState.value.replacingExerciseId
        onExercisePickerDismissed()
        viewModelScope.launch {
            if (replacingId == null) {
                addExercise(exercise)
                _uiState.update { it.withOpened(exercise.id) }
            } else {
                val maxKg = getExerciseMaxUseCase.execute(exercise.id).first().kg
                val previousSets = getLastSessionSetsUseCase.execute(exercise.id)
                _uiState.update { it.withReplaced(replacingId, exercise, maxKg, previousSets) }
                if (_uiState.value.logOf(replacingId) == null) rowInputs.forget(replacingId)
            }
        }
    }

    override fun onOpenExercise(exerciseId: Int) = _uiState.update { it.withOpened(exerciseId) }

    override fun onTyping(exerciseId: Int) = _uiState.update { it.workingOn(exerciseId) }

    override fun onMoveExercise(exerciseId: Int, by: Int) = _uiState.update { state ->
        state.withOrder(exerciseId) { logs, index -> workoutSupersets.move(logs, index, by) }
    }

    override fun onLinkWithNext(exerciseId: Int) = _uiState.update { it.withOrder(exerciseId, workoutSupersets::linkWithNext) }

    override fun onUnlink(exerciseId: Int) = _uiState.update { it.withOrder(exerciseId, workoutSupersets::unlink) }

    override fun onSaveNote(exerciseId: Int, note: String) {
        viewModelScope.launch { exerciseRepository.setExerciseNote(exerciseId, note) }
    }

    override fun onRemoveExercise(exerciseId: Int) {
        if (_uiState.value.restTimerForExerciseId == exerciseId) onSkipRest()
        _uiState.update { it.withoutExercise(exerciseId) }
        rowInputs.forget(exerciseId)
    }

    override fun onAddSetClicked(exerciseId: Int) = _uiState.update { state ->
        state.copy(pendingSetCounts = state.pendingSetCounts + (exerciseId to (state.pendingSetCounts[exerciseId] ?: 0) + 1)).workingOn(exerciseId)
    }

    /** The style a new set gets: the one picked by hand in this workout, else by rep count. */
    private fun styleFor(state: ActiveWorkoutUiState, exerciseId: Int, reps: Int): Long? =
        if (exerciseId in state.pickedStyles) state.pickedStyles[exerciseId]
        else LiftStyle.forReps(liftStyles.value[exerciseId].orEmpty(), reps)?.id

    override fun onLogSet(
        exerciseId: Int, rowKey: String, plannedKey: Int?, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean, setType: SetType
    ) {
        val planned = _uiState.value.plannedSets[exerciseId]?.firstOrNull { it.key == plannedKey }
        val restSeconds = planned?.target?.restSec ?: restSecondsFor(exerciseId)
        _uiState.update { state ->
            val logged = state.withSets(exerciseId) { sets ->
                sets + logSetUseCase.execute(setNumber = sets.size + 1, weightKg = weightKg, reps = reps, rpe = rpe, isFailure = isFailure)
                    .copy(setType = setType, styleId = styleFor(state, exerciseId, reps))
            }.withoutRow(exerciseId, plannedKey)
            val plans = if (setType == SetType.TOP_SET) logged.plannedSets.afterTopSet(state, exerciseId, weightKg) else logged.plannedSets
            logged.copy(plannedSets = plans).workingOn(exerciseId)
        }
        onRowGone(exerciseId, rowKey, logged = RowInput(kg = weightKg.fmtKg(), reps = "$reps"))
        if (_uiState.value.startsRestAfter(exerciseId)) startRest(exerciseId, System.currentTimeMillis() + restSeconds * 1_000L)
        else onSkipRest() // straight on to the next exercise of the superset
    }

    /** A swipe on a row that isn't logged: just one fewer row. */
    override fun onRemovePendingSet(exerciseId: Int, rowKey: String, plannedKey: Int?) {
        _uiState.update { it.withoutRow(exerciseId, plannedKey) }
        onRowGone(exerciseId, rowKey, logged = null)
    }

    private fun onRowGone(exerciseId: Int, rowKey: String, logged: RowInput?) {
        val state = _uiState.value
        val freeRowsLeft = (state.pendingSetCounts[exerciseId] ?: 0) - state.plannedSets[exerciseId].orEmpty().size
        rowInputs.onRowGone(RowId(exerciseId, rowKey), freeRowsLeft, logged)
    }

    /** Per-exercise rest override, else the user's global default. */
    private fun restSecondsFor(exerciseId: Int): Int = _uiState.value.logOf(exerciseId)?.exercise?.restTimerSec ?: _defaultRestSeconds.value

    override fun onSetExerciseRestTimer(exerciseId: Int, seconds: Int?) {
        val limited = seconds?.coerceIn(10, 600)
        viewModelScope.launch { exerciseRepository.setRestTimerSec(exerciseId, limited) }
        _uiState.update { state ->
            state.copy(exerciseLogs = state.exerciseLogs.map { log ->
                if (log.exercise.id == exerciseId) log.copy(exercise = log.exercise.copy(restTimerSec = limited)) else log
            })
        }
    }

    override fun onEditSet(exerciseId: Int, setIndex: Int, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) =
        _uiState.update { state ->
            val edited = state.withSet(exerciseId, setIndex) { set ->
                set.copy(
                    weightKg = weightKg, reps = reps, rpe = rpe, isFailure = isFailure, volumeKg = weightKg * reps,
                    // The automatic style follows the rep count; a hand-picked one stays.
                    styleId = if (set.styleId == styleFor(state, exerciseId, set.reps)) styleFor(state, exerciseId, reps) else set.styleId
                )
            }
            val isTopSet = edited.logOf(exerciseId)?.sets?.getOrNull(setIndex)?.setType == SetType.TOP_SET
            if (isTopSet) edited.copy(plannedSets = state.plannedSets.afterTopSet(state, exerciseId, weightKg)) else edited
        }

    /** A set's type (warm-up / work / top set / back-off). */
    override fun onSetType(exerciseId: Int, setIndex: Int, type: SetType) =
        _uiState.update { state -> state.withSet(exerciseId, setIndex) { it.copy(setType = type) } }

    /** Changes a set's style; the lift's next sets in this workout get it too. */
    override fun onSetStyle(exerciseId: Int, setIndex: Int, styleId: Long?) = _uiState.update { state ->
        state.withSet(exerciseId, setIndex) { it.copy(styleId = styleId) }.copy(pickedStyles = state.pickedStyles + (exerciseId to styleId))
    }

    /** "exerciseId:setIndex:analysisId:setType" — a video analysis saved for a set of this workout. */
    fun onBarPathLinked(value: String) {
        val parts = value.split(':')
        val exerciseId = parts.getOrNull(0)?.toIntOrNull() ?: return
        val setIndex = parts.getOrNull(1)?.toIntOrNull() ?: return
        val analysisId = parts.getOrNull(2)?.toLongOrNull() ?: return
        val type = SetType.fromName(parts.getOrNull(3))
        viewModelScope.launch {
            loaded.await()
            // A set keeps one analysis: drop the one it had.
            val old = _uiState.value.logOf(exerciseId)?.sets?.getOrNull(setIndex)?.analysisId
            _uiState.update { state -> state.withSet(exerciseId, setIndex) { it.copy(analysisId = analysisId, setType = type) } }
            if (old != null && old != analysisId) barPathResultStore.delete(old)
        }
    }

    /** "exerciseId:setIndex:reps" — the user accepted the video's rep count. */
    fun onBarPathRepsUpdate(value: String) {
        val parts = value.split(':')
        val exerciseId = parts.getOrNull(0)?.toIntOrNull() ?: return
        val setIndex = parts.getOrNull(1)?.toIntOrNull() ?: return
        val reps = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 } ?: return
        viewModelScope.launch {
            loaded.await()
            _uiState.update { state ->
                state.withSet(exerciseId, setIndex) {
                    val automatic = it.styleId == styleFor(state, exerciseId, it.reps)
                    it.copy(reps = reps, volumeKg = it.weightKg * reps, styleId = if (automatic) styleFor(state, exerciseId, reps) else it.styleId)
                }
            }
        }
    }

    /** Swipe-delete. The set's video analysis (if any) is only deleted once the Undo bar is gone. */
    override fun onDeleteSet(exerciseId: Int, setIndex: Int) {
        onDeleteCommitted() // an earlier delete whose Undo bar was replaced is now final
        _uiState.update { it.withDeletedSet(exerciseId, setIndex) }
    }

    override fun onUndoDelete() = _uiState.update { it.withRestoredSet() }

    /** The Undo bar went away without Undo: the delete is final. */
    override fun onDeleteCommitted() {
        val deleted = _uiState.value.deletedSet ?: return
        _uiState.update { it.copy(deletedSet = null) }
        deleted.set.analysisId?.let { id -> viewModelScope.launch { barPathResultStore.delete(id) } }
    }

    private fun startRest(exerciseId: Int, endsMs: Long) {
        restOverJob?.cancel()
        _uiState.update {
            it.copy(
                restTimerForExerciseId = exerciseId, restEndsMs = endsMs, isRestOver = false,
                restTimerSecondsRemaining = secondsLeft(endsMs, System.currentTimeMillis())
            )
        }
        restTimer.start(endsMs)
    }

    override fun onSkipRest() {
        restTimer.stop()
        restOverJob?.cancel()
        clearRest(isRestOver = false)
    }

    override fun onAdjustRestTimer(deltaSec: Int) {
        val state = _uiState.value
        val seconds = ((state.restTimerSecondsRemaining ?: return) + deltaSec).coerceIn(10, 600)
        startRest(state.restTimerForExerciseId ?: return, System.currentTimeMillis() + seconds * 1_000L)
    }

    private fun onRestSecond(secondsLeft: Int) {
        _uiState.update { it.copy(restTimerSecondsRemaining = secondsLeft) }
        if (secondsLeft == 3) restTimerSoundPlayer.playTick(restTimerSoundsEnabled.value)
    }

    private fun onRestEnd(isLate: Boolean) {
        clearRest(isRestOver = !isLate)
        if (isLate) return
        restTimerSoundPlayer.playGong(restTimerSoundsEnabled.value)
        restOverJob = viewModelScope.launch {
            delay(REST_OVER_MS)
            _uiState.update { it.copy(isRestOver = false) }
        }
    }

    private fun clearRest(isRestOver: Boolean) = _uiState.update {
        it.copy(restTimerSecondsRemaining = null, restTimerForExerciseId = null, restEndsMs = null, isRestOver = isRestOver)
    }

    override fun onFinishWorkout() {
        val exerciseLogs = workoutSupersets.clean(_uiState.value.exerciseLogs.filter { it.sets.isNotEmpty() })
        if (exerciseLogs.isEmpty() || isFinishing) return
        isFinishing = true
        onSkipRest()
        viewModelScope.launch {
            val start = _start.value
            val sessionId = finishWorkoutUseCase.execute(
                startedMs = start.startedMs, durationMs = start.durationMs(System.currentTimeMillis()),
                exerciseLogs = exerciseLogs, programDayId = start.programDayId, templateId = start.templateId
            )
            _uiState.update { it.copy(completedSessionId = sessionId) }
        }
    }

    private companion object {
        const val TYPING_PAUSE_MS = 500L
        const val REST_OVER_MS = 3_000L
    }
}
