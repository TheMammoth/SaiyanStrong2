package com.saiyanstrong.presentation.screens.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.OpenRow
import com.saiyanstrong.domain.model.PickedStyle
import com.saiyanstrong.domain.model.RepeatOf
import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.WarmupSet
import com.saiyanstrong.domain.model.WarmupSettings
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.model.weightStepKg
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.LiftStyleRepository
import com.saiyanstrong.domain.repository.MechanicsRepository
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
    restTimerSoundPlayer: RestTimerSoundPlayer,
    private val barPathRepository: BarPathRepository,
    private val barPathResultStore: BarPathResultStore,
    private val savedStateHandle: SavedStateHandle,
    private val userRepository: UserRepository,
    mechanicsRepository: MechanicsRepository,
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

    private val restTimerSoundsEnabled = MutableStateFlow(true)
    private val rest = WorkoutRest(
        viewModelScope, _uiState, playTick = { restTimerSoundPlayer.playTick(restTimerSoundsEnabled.value) },
        playGong = { restTimerSoundPlayer.playGong(restTimerSoundsEnabled.value) }
    )
    val restSeconds: StateFlow<Int?> = rest.seconds
    /** The last time a set was unticked. */
    private var untickedMs = 0L

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _defaultRestSeconds = MutableStateFlow(REST_DURATION_SECONDS)
    val defaultRestSeconds: StateFlow<Int> = _defaultRestSeconds.asStateFlow()

    /** Exercise id → its styles (squat, bench, deadlift). */
    val liftStyles: StateFlow<Map<Int, List<LiftStyle>>> = liftStyleRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** For the kJ next to each logged set; null while loading. */
    val workContext: StateFlow<WorkContext?> = getWorkContextUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Analysis id → thumbnail/PR for sets with a video analysis (recorded during this workout), also unticked ones. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val analysisSummaries: StateFlow<Map<Long, VideoAnalysisSummary>> = _uiState
        .map { state -> state.exerciseLogs.flatMap { log -> log.sets.mapNotNull { it.analysisId } } + state.openVideos() }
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
        userRepository.getWarmupSettings().onEach { saved ->
            val starts = mechanicsRepository.getAll().mapNotNull { (id, lift) -> lift.warmupFrom?.let { id to it } }.toMap()
            _uiState.update { it.copy(warmupStarts = starts, warmupSettings = saved) }
        }.launchIn(viewModelScope)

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
        draft.rest?.takeIf { it.endsMs > System.currentTimeMillis() }?.let { rest.start(RunningRest(it.exerciseId, it.endsMs, it.setMs)) }
    }

    /** The exercises of the workout to repeat, the template or the program's day. */
    private suspend fun preload() {
        val sessionId = idArgument("repeatSessionId")
        val templateId = _start.value.templateId
        when {
            sessionId != null -> repeat(sessionId)
            templateId != null -> plan(progressLoadsUseCase.plannedExercises(templateId, _start.value.programDayId))
        }
        _uiState.update { it.copy(exerciseLogs = workoutSupersets.clean(it.exerciseLogs)) }
    }

    /** All sets of a finished workout. It's a new workout: it doesn't belong to the old one's template or program. */
    private suspend fun repeat(sessionId: Long) {
        val session = sessionRepository.getSessionById(sessionId).first() ?: return
        val exercises = exerciseRepository.getAllExercises().first().associateBy { it.id }
        session.exerciseLogs.sortedBy { it.orderIndex }.forEach { log ->
            val exercise = exercises[log.exercise.id] ?: return@forEach
            addExercise(
                exercise, sameRows(log.sets, exercise.weightStepKg), supersetGroup = log.supersetGroup,
                repeatOf = RepeatOf(session.dateMs, log.sets.size).takeIf { log.sets.isNotEmpty() }
            )
        }
    }

    private suspend fun plan(planned: List<TemplateExercise>) {
        val exercises = exerciseRepository.getAllExercises().first().associateBy { it.id }
        planned.forEach { item ->
            val exercise = exercises[item.exerciseId] ?: return@forEach
            val maxKg = if (item.sets.isEmpty()) null else getExerciseMaxUseCase.execute(exercise.id).first().kg
            addExercise(exercise, planRows(item.sets, maxKg, exercise.weightStepKg), item.note, item.supersetGroup)
        }
    }

    /** Writes every change to the file, typed numbers half a second after the last key. */
    @OptIn(FlowPreview::class)
    private suspend fun keepSaved(untouched: WorkoutDraft?) {
        val typed = rowInputs.all.debounce(TYPING_PAUSE_MS).onStart { emit(rowInputs.all.value) }
        // Always with what is typed right now: an unticked set comes with its numbers.
        combine(_uiState, typed) { state, _ -> state.toDraft(_start.value, rowInputs.all.value) }
            .distinctUntilChanged()
            .dropWhile { it == untouched }
            .conflate()
            .collect { workoutDraftRepository.save(this, it) }
    }

    private suspend fun addExercise(
        exercise: Exercise, planned: List<OpenRow> = emptyList(), note: String? = null, supersetGroup: Int? = null, repeatOf: RepeatOf? = null
    ) {
        // First, so the new rows can start from last time's numbers.
        val previousSets = getLastSessionSetsUseCase.execute(exercise.id)
        _uiState.update { it.withAdded(exercise, planned, note, supersetGroup, previousSets, repeatOf) }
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
        rest.onExerciseRemoved(exerciseId)
        _uiState.update { it.withoutExercise(exerciseId) }
        rowInputs.forget(exerciseId)
    }

    override fun onAddSetClicked(exerciseId: Int) = _uiState.update { state ->
        state.withRows(exerciseId) { it + OpenRow(state.nextRowKey(exerciseId)) }.workingOn(exerciseId)
    }

    override fun onSameAsLastTime(exerciseId: Int) {
        onUndoGone()
        _uiState.update { it.withLastTime(exerciseId).workingOn(exerciseId) }
    }

    override fun onAddWarmups(exerciseId: Int, warmups: List<WarmupSet>, restSec: Int, settings: WarmupSettings?) {
        onUndoGone()
        val replaced = _uiState.value.rowsOf(exerciseId).filter { it.isReplaceableWarmup }.map { it.key }
        val inputs = replaced.mapNotNull { key -> rowInputs[RowId(exerciseId, key)]?.let { key to it } }.toMap()
        _uiState.update { it.withWarmups(exerciseId, warmups, restSec, inputs).workingOn(exerciseId) }
        inputs.keys.forEach { rowInputs[RowId(exerciseId, it)] = null }
        if (settings != null) viewModelScope.launch { userRepository.setWarmupSettings(exerciseId, settings) }
    }

    /** The style a new set gets: the one picked by hand for the set or in this workout, else by rep count. */
    private fun styleFor(state: ActiveWorkoutUiState, exerciseId: Int, reps: Int, picked: PickedStyle? = null): Long? = when {
        picked != null -> picked.id
        exerciseId in state.pickedStyles -> state.pickedStyles[exerciseId]
        else -> LiftStyle.forReps(liftStyles.value[exerciseId].orEmpty(), reps)?.id
    }

    override fun onLogSet(exerciseId: Int, rowKey: String, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {
        val state = _uiState.value
        val nowMs = System.currentTimeMillis()
        // Not there any more, or just unticked: the second tap of a double tap.
        val row = state.rowsOf(exerciseId).firstOrNull { it.key == rowKey } ?: return
        if (nowMs - untickedMs in 0 until DOUBLE_TAP_MS) return
        val set = logSetUseCase
            .execute(setNumber = state.logOf(exerciseId)?.sets.orEmpty().size + 1, weightKg = weightKg, reps = reps, rpe = rpe, isFailure = isFailure)
            .copy(setType = row.setType, styleId = styleFor(state, exerciseId, reps, row.style), analysisId = row.analysisId)
        _uiState.update { it.withTicked(exerciseId, row, set).workingOn(exerciseId) }
        rowInputs[RowId(exerciseId, rowKey)] = null
        if (_uiState.value.startsRestAfter(exerciseId)) startRest(exerciseId, row.restSec ?: restSecondsFor(exerciseId), set.timestampMs)
        else rest.stop() // straight on to the next exercise of the superset
    }

    override fun onUntickSet(exerciseId: Int, setMs: Long, weightKg: Double, reps: Int) {
        val state = _uiState.value
        val nowMs = System.currentTimeMillis()
        if (nowMs - setMs in 0 until DOUBLE_TAP_MS) return
        val set = state.logOf(exerciseId)?.sets?.firstOrNull { it.timestampMs == setMs } ?: return
        untickedMs = nowMs
        val rowKey = set.row?.key ?: state.nextRowKey(exerciseId)
        // The automatic style follows the rep count, so only a hand-picked one is kept.
        val style = if (set.styleId == styleFor(state, exerciseId, set.reps)) null else PickedStyle(set.styleId)
        // First, because the row reads it once, when it appears.
        rowInputs[RowId(exerciseId, rowKey)] = RowInput(weightKg.kgText(), "$reps", set.rpe, set.isFailure)
        _uiState.update { it.withUnticked(exerciseId, setMs, rowKey, style).workingOn(exerciseId) }
        rest.onUnticked(setMs)
    }

    /** A swipe on a row that isn't logged. */
    override fun onRemoveRow(exerciseId: Int, rowKey: String) {
        onUndoGone()
        val id = RowId(exerciseId, rowKey)
        _uiState.update { it.withoutRow(exerciseId, rowKey, rowInputs[id]) }
        rowInputs[id] = null
    }

    override fun onRowType(exerciseId: Int, rowKey: String, type: SetType) =
        _uiState.update { state -> state.withRow(exerciseId, rowKey) { it.copy(setType = type) } }

    /** As with [onSetStyle], the lift's next sets in this workout get it too. */
    override fun onRowStyle(exerciseId: Int, rowKey: String, styleId: Long?) = _uiState.update { state ->
        state.withRow(exerciseId, rowKey) { it.copy(style = PickedStyle(styleId)) }.copy(pickedStyles = state.pickedStyles + (exerciseId to styleId))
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

    private fun startRest(exerciseId: Int, seconds: Int, setMs: Long?) =
        rest.start(RunningRest(exerciseId, System.currentTimeMillis() + seconds * 1_000L, setMs))

    override fun onStartRest(exerciseId: Int, seconds: Int) =
        startRest(exerciseId, seconds, _uiState.value.logOf(exerciseId)?.sets?.lastOrNull()?.timestampMs)

    override fun onSetRest(exerciseId: Int, rowKey: String?, seconds: Int) =
        changeRest(exerciseId) { _uiState.update { it.withOwnRest(exerciseId, rowKey, seconds) } }

    override fun onSetRestForAll(exerciseId: Int, seconds: Int) = changeRest(exerciseId) {
        onSetExerciseRestTimer(exerciseId, seconds)
        _uiState.update { it.withoutOwnRest(exerciseId) }
    }

    /** When the rest that is running gets another length, its end moves too. */
    private fun changeRest(exerciseId: Int, change: () -> Unit) {
        fun seconds() = _uiState.value.restAfterLastSet(exerciseId, _defaultRestSeconds.value)
        val before = seconds()
        change()
        val lastSetMs = _uiState.value.logOf(exerciseId)?.sets?.lastOrNull()?.timestampMs
        if (seconds() != before && lastSetMs != null && _uiState.value.rest?.setMs == lastSetMs) rest.adjust(seconds() - before)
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
            if (isTopSet) edited.withTopSet(exerciseId, weightKg) else edited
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
        onUndoGone() // an earlier delete whose Undo bar was replaced is now final
        _uiState.update { it.withDeletedSet(exerciseId, setIndex) }
    }

    override fun onUndo() {
        when (val undo = _uiState.value.undo) {
            is RemovedRow -> rowInputs[RowId(undo.exerciseId, undo.row.key)] = undo.input
            // Their keys are free again, so a new row must not find what was typed in them.
            is FilledRows -> undo.newKeys.forEach { rowInputs[RowId(undo.exerciseId, it)] = null }
            is AddedWarmups -> {
                undo.newKeys.forEach { rowInputs[RowId(undo.exerciseId, it)] = null }
                undo.inputs.forEach { (key, input) -> rowInputs[RowId(undo.exerciseId, key)] = input }
            }
            is DeletedSet, null -> Unit
        }
        _uiState.update { it.withUndone() }
    }

    /** The Undo bar went away without Undo: the delete is final. */
    override fun onUndoGone() {
        val analysisId = when (val undo = _uiState.value.undo) {
            is DeletedSet -> undo.set.analysisId
            is RemovedRow -> undo.row.analysisId
            is FilledRows, is AddedWarmups, null -> null
        }
        _uiState.update { it.copy(undo = null) }
        analysisId?.let { id -> viewModelScope.launch { barPathResultStore.delete(id) } }
    }

    override fun onSkipRest() = rest.skip()

    override fun onUndoSkipRest() = rest.undoSkip()

    override fun onAdjustRestTimer(deltaSec: Int) = rest.adjust(deltaSec)

    override fun onFinishWorkout() {
        val exerciseLogs = workoutSupersets.clean(_uiState.value.exerciseLogs.filter { it.sets.isNotEmpty() })
        if (exerciseLogs.isEmpty() || isFinishing) return
        isFinishing = true
        rest.stop()
        val openVideos = _uiState.value.openVideos()
        viewModelScope.launch {
            val start = _start.value
            val sessionId = finishWorkoutUseCase.execute(
                startedMs = start.startedMs, durationMs = start.durationMs(System.currentTimeMillis()),
                exerciseLogs = exerciseLogs, programDayId = start.programDayId, templateId = start.templateId
            )
            _uiState.update { it.copy(completedSessionId = sessionId) }
            openVideos.forEach { barPathResultStore.delete(it) } // their sets weren't ticked, and the app asked
        }
    }

    private companion object {
        const val TYPING_PAUSE_MS = 500L
        /** A second tap this soon doesn't undo the first one. */
        const val DOUBLE_TAP_MS = 500L
    }
}
