package com.zudon.app.presentation.screens.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.PickedStyle
import com.zudon.app.domain.model.RepeatOf
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TemplateExercise
import com.zudon.app.domain.model.VideoAnalysisSummary
import com.zudon.app.domain.model.WarmupSet
import com.zudon.app.domain.model.WarmupSettings
import com.zudon.app.domain.model.WorkoutDraft
import com.zudon.app.domain.model.weightStepKg
import com.zudon.app.domain.repository.BarPathRepository
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.repository.LiftStyleRepository
import com.zudon.app.domain.repository.MechanicsRepository
import com.zudon.app.domain.repository.PendingClipRepository
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.repository.TemplateRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.repository.WorkoutDraftRepository
import com.zudon.app.domain.usecase.FinishWorkoutUseCase
import com.zudon.app.domain.usecase.GetExerciseMaxUseCase
import com.zudon.app.domain.usecase.GetLastSessionSetsUseCase
import com.zudon.app.domain.usecase.GetWorkContextUseCase
import com.zudon.app.domain.usecase.LoadRunningWorkoutUseCase
import com.zudon.app.domain.usecase.LogSetUseCase
import com.zudon.app.domain.usecase.ProgressLoadsUseCase
import com.zudon.app.domain.util.WorkContext
import com.zudon.app.presentation.screens.barpath.BarPathResultStore
import com.zudon.app.util.rest.RestTimerController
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch

@HiltViewModel
class ActiveWorkoutViewModel @Inject constructor(
    private val exerciseRepository: ExerciseRepository,
    logSetUseCase: LogSetUseCase,
    private val finishWorkoutUseCase: FinishWorkoutUseCase,
    private val loadRunningWorkoutUseCase: LoadRunningWorkoutUseCase,
    private val getLastSessionSetsUseCase: GetLastSessionSetsUseCase,
    private val progressLoadsUseCase: ProgressLoadsUseCase,
    private val getExerciseMaxUseCase: GetExerciseMaxUseCase,
    private val sessionRepository: SessionRepository,
    private val templateRepository: TemplateRepository,
    private val workoutDraftRepository: WorkoutDraftRepository,
    private val rest: RestTimerController,
    private val barPathRepository: BarPathRepository,
    barPathResultStore: BarPathResultStore,
    pendingClips: PendingClipRepository,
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
    private val typedSets = TypedSets()
    /** As the workout was at its start, until something changes. */
    private var untouched: WorkoutDraft? = null

    private val ticker = SetTicker(
        _uiState, rowInputs, rest, logSetUseCase, liftStyles = { liftStyles.value }, defaultRestSeconds = { _defaultRestSeconds.value }
    )
    internal val videoLinks = WorkoutVideoLinks(viewModelScope, _uiState, loaded, barPathResultStore, pendingClips, saveNow = ::saveNow) { state, id, reps ->
        ticker.styleFor(state, id, reps)
    }

    val restSeconds: StateFlow<Int?> = rest.seconds

    val elapsedSeconds: StateFlow<Int> = flow {
        while (true) {
            emit((_start.value.durationMs(System.currentTimeMillis()) / 1000).toInt())
            delay(1000)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _defaultRestSeconds = MutableStateFlow(REST_DURATION_SECONDS)
    val defaultRestSeconds: StateFlow<Int> = _defaultRestSeconds.asStateFlow()

    val hasOwnPad: StateFlow<Boolean> = userRepository.getHasOwnNumberPad().stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Exercise id → its styles; only the lifts of [com.zudon.app.domain.model.StyledLift] have some. */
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
        rest.state.onEach { now -> _uiState.update { it.copy(rest = now.rest, isRestOver = now.isOver, skippedRest = now.skipped) } }
            .launchIn(viewModelScope)
        exerciseRepository.getExerciseNotes()
            .onEach { notes -> _uiState.update { it.copy(exerciseNotes = notes) } }
            .launchIn(viewModelScope)
        userRepository.getWarmupSettings().onEach { saved ->
            val mechanics = mechanicsRepository.getAll()
            val starts = mechanics.mapNotNull { (id, lift) -> lift.warmupFrom?.let { id to it } }.toMap()
            _uiState.update { it.copy(warmupStarts = starts, warmupSettings = saved, filmable = mechanics.filterValues { lift -> lift.filmedBy != null }.keys) }
        }.launchIn(viewModelScope)

        viewModelScope.launch {
            // An unfinished workout always comes first; the app asks before another one is started.
            val saved = loadRunningWorkoutUseCase.execute()?.resumedAt(System.currentTimeMillis())
            workoutDraftRepository.takeOver(this@ActiveWorkoutViewModel)
            if (saved != null) restore(saved.withoutLostClips(videoLinks::isThere)) else preload()
            // Also for the file of a version that didn't keep it.
            _start.value.templateId?.takeIf { _start.value.planName.isEmpty() }?.let { id ->
                val name = templateRepository.getTemplate(id).first()?.name.orEmpty()
                _start.update { it.copy(planName = name) }
            }
            _uiState.update { it.withFirstOpen().copy(isLoaded = true) }
            loaded.complete(Unit)
            // A workout nobody touched isn't worth a file: it can be started again the same way.
            combine(_uiState, rowInputs.all) { state, typed -> state.barContent(typed)?.nextLine() }
                .distinctUntilChanged().onEach(rest::showNext).launchIn(viewModelScope)
            untouched = if (saved == null) currentDraft() else null
            keepSaved()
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
        rest.resume(draft.rest)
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
        _start.update { it.copy(planName = session.title) }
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
    private suspend fun keepSaved() {
        val typed = rowInputs.all.debounce(TYPING_PAUSE_MS).onStart { emit(rowInputs.all.value) }
        // Always with what is typed right now: an unticked set comes with its numbers.
        combine(_uiState, typed, _start) { state, _, start -> state.toDraft(start, rowInputs.all.value) }
            .distinctUntilChanged()
            .dropWhile { it == untouched }
            .conflate()
            .collect {
                untouched = null
                workoutDraftRepository.save(this, it)
            }
    }

    override fun onTypeSet(exerciseId: Int, setMs: Long, typed: TypedNumbers?) = typedSets.put(exerciseId, setMs, typed)

    /** Doesn't wait for the pause of [keepSaved]: the screen may be gone by then. */
    override fun onStopTyping() {
        saveTypedSets()
        // Also when Back closes the screen in the same moment.
        if (loaded.isCompleted && currentDraft() != untouched) viewModelScope.launch(NonCancellable) { saveNow() }
    }

    /** The screen closes or another one opens, but the workout goes on, also one that nobody touched yet. */
    fun onLeaveRunning() { untouched = null; onStopTyping() }

    private fun currentDraft() = _uiState.value.toDraft(_start.value, rowInputs.all.value)

    private suspend fun saveNow() = if (isFinishing) Unit else workoutDraftRepository.save(this, currentDraft())

    private fun saveTypedSets() {
        val typed = typedSets.takeAll()
        if (typed.isNotEmpty()) _uiState.update { state -> state.withTypedSets(typed) { id, reps -> ticker.styleFor(state, id, reps) } }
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

    override fun onOpenExercise(exerciseId: Int) {
        saveTypedSets()
        _uiState.update { it.withOpened(exerciseId) }
    }

    override fun onTyping(exerciseId: Int) {
        saveTypedSets() // the exercise of the cell before may close now
        _uiState.update { it.workingOn(exerciseId) }
    }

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
        val clips = _uiState.value.clipsOf(exerciseId)
        _uiState.update { it.withoutExercise(exerciseId) }
        videoLinks.delete(emptyList(), clips) // the app asked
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

    override fun onLogSet(exerciseId: Int, rowKey: String, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) =
        ticker.onTick(RowId(exerciseId, rowKey), RowValues(weightKg, reps, rpe, isFailure))

    /** For the camera: the set [row] will be, and its place in the list. */
    fun setToFilm(row: RowId): Pair<Int, SetLog>? {
        onUndoGone()
        return ticker.setToFilm(row)
    }

    /** The recording of [row] was stopped at [stoppedMs]. The workout may still be coming back from its file. */
    fun onFilmed(row: RowId, stoppedMs: Long) {
        viewModelScope.launch {
            loaded.await()
            ticker.onFilmed(row, stoppedMs)
        }
    }

    override fun onTickInBar(exerciseId: Int, rowKey: String, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {
        onUndoGone()
        onLogSet(exerciseId, rowKey, weightKg, reps, rpe, isFailure)
        _uiState.update { it.withTickedInBar(exerciseId, rowKey) }
    }

    override fun onUntickSet(exerciseId: Int, setMs: Long, weightKg: Double, reps: Int) {
        typedSets.put(exerciseId, setMs, null) // they come with the row
        ticker.onUntick(exerciseId, setMs, weightKg, reps)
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

    override fun onSetExerciseRestTimer(exerciseId: Int, seconds: Int?) {
        val limited = seconds?.coerceIn(10, 600)
        viewModelScope.launch { exerciseRepository.setRestTimerSec(exerciseId, limited) }
        _uiState.update { it.withRestTimer(exerciseId, limited) }
    }

    override fun onStartRest(exerciseId: Int, seconds: Int) =
        ticker.startRest(exerciseId, seconds, _uiState.value.logOf(exerciseId)?.sets?.lastOrNull()?.timestampMs)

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

    override fun onEditSet(exerciseId: Int, setIndex: Int, weightKg: Double, reps: Int, rpe: Float?, isFailure: Boolean) {
        _uiState.value.logOf(exerciseId)?.sets?.getOrNull(setIndex)?.let { typedSets.put(exerciseId, it.timestampMs, null) }
        _uiState.update { state -> state.withEdited(exerciseId, setIndex, weightKg, reps, rpe, isFailure) { ticker.styleFor(state, exerciseId, it) } }
    }

    /** A set's type (warm-up / work / top set / back-off). */
    override fun onSetType(exerciseId: Int, setIndex: Int, type: SetType) =
        _uiState.update { state -> state.withSet(exerciseId, setIndex) { it.copy(setType = type) } }

    /** Changes a set's style; the lift's next sets in this workout get it too. */
    override fun onSetStyle(exerciseId: Int, setIndex: Int, styleId: Long?) = _uiState.update { state ->
        state.withSet(exerciseId, setIndex) { it.copy(styleId = styleId) }.copy(pickedStyles = state.pickedStyles + (exerciseId to styleId))
    }

    /** Swipe-delete. The set's video analysis (if any) is only deleted once the Undo bar is gone. */
    override fun onDeleteSet(exerciseId: Int, setIndex: Int) {
        onUndoGone() // an earlier delete whose Undo bar was replaced is now final
        saveTypedSets() // Undo brings it back with what was typed
        _uiState.update { it.withDeletedSet(exerciseId, setIndex) }
    }

    override fun onUndo() {
        val undo = _uiState.value.undo
        if (undo is TickedSet) _uiState.value.logOf(undo.exerciseId)?.sets?.firstOrNull { it.timestampMs == undo.setMs }
            ?.let { return onUntickSet(undo.exerciseId, undo.setMs, it.weightKg, it.reps) }
        undo?.let(rowInputs::bringBack)
        _uiState.update { it.withUndone() }
    }

    /** The Undo bar went away without Undo: the delete is final. */
    override fun onUndoGone() {
        val undo = _uiState.value.undo ?: return
        _uiState.update { it.copy(undo = null) }
        videoLinks.delete(listOfNotNull(undo.video), listOfNotNull(undo.clip))
    }

    /** Ask once, at the first rest, whether it may be shown on the lock screen. */
    val asksForNotification: StateFlow<Boolean> = userRepository.getRestNotificationAsked().map { !it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun onNotificationAsked() { viewModelScope.launch { userRepository.setRestNotificationAsked() } }
    fun onNotificationsAllowed() = rest.onNotificationsAllowed()

    override fun onSkipRest() = rest.skip()
    override fun onUndoSkipRest() = rest.undoSkip()
    override fun onAdjustRestTimer(deltaSec: Int) = rest.adjust(deltaSec)

    override fun onFinishWorkout() {
        saveTypedSets()
        val exerciseLogs = workoutSupersets.clean(_uiState.value.exerciseLogs.filter { it.sets.isNotEmpty() })
        if (exerciseLogs.isEmpty() || isFinishing) return
        isFinishing = true
        rest.stop()
        onUndoGone()
        val openVideos = _uiState.value.openVideos()
        val openClips = _uiState.value.openClips()
        viewModelScope.launch {
            val start = _start.value
            val draft = currentDraft().copy(rest = null)
            val sessionId = finishWorkoutUseCase.execute(draft, start.durationMs(System.currentTimeMillis()), exerciseLogs)
            _uiState.update { it.copy(completedSessionId = sessionId) }
            videoLinks.deleteAll(openVideos, openClips) // their sets weren't ticked, and the app asked
        }
    }

    override fun onRename(title: String) = _start.update { it.copy(title = title.trim()) }
    override fun onSaveWorkoutNote(note: String) = _start.update { it.copy(note = note.trim()) }
    override fun onPickStart(startMs: Long) = _start.update { it.copy(pickedStartMs = startMs) }

    override fun onThrowAway() {
        if (isFinishing) return
        isFinishing = true
        onUndoGone() // the video of a set swiped away a moment ago goes too
        rest.stop()
        val draft = _uiState.value.toDraft(_start.value, emptyMap())
        viewModelScope.launch {
            workoutDraftRepository.delete(draft.startedMs)
            videoLinks.deleteAll(draft.analysisIds, draft.clips.map { it.fileName })
            _uiState.update { it.copy(isThrownAway = true) }
        }
    }

    override fun onCleared() = videoLinks.onClosed(_uiState.value.undo)

    private companion object {
        const val TYPING_PAUSE_MS = 500L
    }
}
