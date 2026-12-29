package com.zudon.app.presentation.screens.session_complete

import com.zudon.app.domain.model.VideoAnalysisSummary
import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.PendingClip
import com.zudon.app.domain.model.PowerLevel
import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkoutSession
import com.zudon.app.domain.repository.BarPathRepository
import com.zudon.app.domain.repository.PendingClipRepository
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.model.TemplateExercise
import com.zudon.app.domain.model.toTemplateSet
import com.zudon.app.domain.repository.TemplateRepository
import com.zudon.app.domain.usecase.ChangeWorkoutTimesUseCase
import com.zudon.app.domain.usecase.DeleteSessionUseCase
import com.zudon.app.domain.usecase.GetEvolutionStageUseCase
import com.zudon.app.domain.usecase.NewStageUseCase
import com.zudon.app.domain.util.OneDrop
import com.zudon.app.domain.util.StageStep
import com.zudon.app.util.DropPlayer
import com.zudon.app.util.RankSound
import com.zudon.app.util.SessionShareImageSaver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import com.zudon.app.domain.repository.ProgramRepository
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.SessionPrs
import com.zudon.app.domain.util.SetPr
import com.zudon.app.domain.util.artFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/** What stands before the finished workout. */
sealed interface PrStep {
    /** Just finished, and the PRs aren't known yet. */
    data object Looking : PrStep
    /** The PR page. [prs]: 1RM PRs first, then the biggest. */
    data class Page(val prs: List<SetPr>) : PrStep
    data object Done : PrStep
}

data class SessionCompleteUiState(
    val prStep: PrStep = PrStep.Done,
    val session: WorkoutSession? = null,
    val powerLevel: PowerLevel? = null,
    /** The rank this workout reached; its panel stays on the page. */
    val newRank: Rank? = null,
    val isLoading: Boolean = true,
    val titleInput: String = "",
    val noteInput: String = "",
    /** Back to where it was opened from. */
    val isClosed: Boolean = false,
    val isDone: Boolean = false,
    /** A stage reached by this workout and not shown yet; set together with [isDone]. */
    val newStage: StageStep? = null,
    val isDeleted: Boolean = false,
    val isTemplateSaved: Boolean = false
)

data class ExerciseRow(
    val name: String,
    val bestWeightKg: Double,
    val estOneRmKg: Double,
    val totalReps: Int,
    val totalSets: Int,
    val sets: List<SetLog> = emptyList(),
    val exerciseId: Int = 0,
    val logId: Long = 0,
    /** Reps of the set with [bestWeightKg]. */
    val bestReps: Int = 0,
    val art: LiftArt = LiftArt(null, HeroPose.PLATE)
)

/** The place of the workout among the others. Follows every change of a set, also in older workouts. */
data class Chapter(
    val number: Int? = null,
    /** 1RM PRs first, then the biggest. */
    val prs: List<SetPr> = emptyList(),
    /** The workout [prs] was worked out from. */
    val session: WorkoutSession? = null,
    /** The next day of the running program; only for the last workout. */
    val nextDay: String? = null
)

data class TypedSet(val weightKg: Double, val reps: Int, val isFailure: Boolean)

@HiltViewModel
class SessionCompleteViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val templateRepository: TemplateRepository,
    private val barPathRepository: BarPathRepository,
    private val pendingClipRepository: PendingClipRepository,
    private val sessionShareImageSaver: SessionShareImageSaver,
    private val deleteSessionUseCase: DeleteSessionUseCase,
    private val newStageUseCase: NewStageUseCase,
    private val changeWorkoutTimesUseCase: ChangeWorkoutTimesUseCase,
    private val dropPlayer: DropPlayer,
    programRepository: ProgramRepository,
    getEvolutionStageUseCase: GetEvolutionStageUseCase,
    getWorkContextUseCase: com.zudon.app.domain.usecase.GetWorkContextUseCase,
    liftStyleRepository: com.zudon.app.domain.repository.LiftStyleRepository,
    private val userRepository: com.zudon.app.domain.repository.UserRepository,
    bodyProfileRepository: com.zudon.app.domain.repository.BodyProfileRepository
) : ViewModel() {

    private val sessionId: Long = checkNotNull(savedStateHandle["sessionId"])

    /** Opened right after the workout, not from the history. */
    val isJustFinished: Boolean = savedStateHandle["finished"] ?: false
    private var leaving: Job? = null

    /** Remembered in the saved state, so there's no second drop after a restart. */
    private val oneDrop = OneDrop(isJustFinished, isUsed = { savedStateHandle[DROP_DONE] ?: false }, setUsed = { savedStateHandle[DROP_DONE] = true })

    /** The panel of the new rank has moved: not again after turning the phone or a restart. */
    val isRankPlayed: Boolean get() = savedStateHandle[RANK_PLAYED] ?: false
    private val rankSound = RankSound(dropPlayer)

    private val _uiState = MutableStateFlow(SessionCompleteUiState(newRank = Rank.ofKey(savedStateHandle[NEW_RANK])))
    val uiState: StateFlow<SessionCompleteUiState> = _uiState.asStateFlow()

    val hasOwnPad: StateFlow<Boolean> = userRepository.getHasOwnNumberPad().stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Exercise id → its styles; only the lifts of [com.zudon.app.domain.model.StyledLift] have some. */
    val liftStyles: StateFlow<Map<Int, List<com.zudon.app.domain.model.LiftStyle>>> = liftStyleRepository.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun onSetStyle(setLogId: Long, styleId: Long?) {
        viewModelScope.launch { sessionRepository.updateSetStyle(sessionId, setLogId, styleId) }
    }

    /** One-time card: no body measurements yet, and the card wasn't used or closed before. */
    val showMeasureBodyCard: StateFlow<Boolean> =
        combine(bodyProfileRepository.getLatest(), userRepository.getMeasureBodyCardDone()) { profile, done -> profile == null && !done }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onMeasureBodyCardDone() {
        viewModelScope.launch { userRepository.setMeasureBodyCardDone() }
    }

    /** What kJ is calculated from; null while loading. */
    val workContext: StateFlow<com.zudon.app.domain.util.WorkContext?> = getWorkContextUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** null while loading. */
    val chapter: StateFlow<Chapter?> = combine(sessionRepository.getAllSessions(), programRepository.getActiveProgram()) { sessions, program ->
        val number = SessionPrs.chapterNumber(sessions, sessionId)
        Chapter(
            number = number,
            prs = SessionPrs.bySession(sessions)[sessionId].orEmpty(),
            session = sessions.firstOrNull { it.id == sessionId },
            nextDay = program?.today?.template?.name?.takeIf { number == sessions.size && it.isNotBlank() }
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val exerciseRows: StateFlow<List<ExerciseRow>> = _uiState
        .map { state ->
            state.session?.exerciseLogs?.map { log ->
                val best = log.sets.maxByOrNull { it.weightKg }
                val oneRm = best?.let {
                    if (it.reps == 1) it.weightKg else it.weightKg * (1.0 + it.reps / 30.0)
                } ?: 0.0
                ExerciseRow(
                    name = log.exercise.name,
                    bestWeightKg = best?.weightKg ?: 0.0,
                    estOneRmKg = oneRm,
                    totalReps = log.sets.sumOf { it.reps },
                    totalSets = log.sets.size,
                    sets = log.sets,
                    exerciseId = log.exercise.id,
                    logId = log.id,
                    bestReps = best?.reps ?: 0,
                    art = artFor(log.exercise)
                )
            } ?: emptyList()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val barPathBySetId: StateFlow<Map<Long, BarPathAnalysis>> = exerciseRows
        .flatMapLatest { rows ->
            barPathRepository.getBarPathMetricsForSets(rows.flatMap { row -> row.sets.map { it.id } })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Set id → its video analysis (thumbnail + PR badge on the set row). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val analysesBySetId: StateFlow<Map<Long, VideoAnalysisSummary>> = exerciseRows
        .flatMapLatest { rows ->
            barPathRepository.getAnalysisSummariesForSets(rows.flatMap { row -> row.sets.map { it.id } })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Set id → its video that isn't analysed yet. */
    val clipsBySetId: StateFlow<Map<Long, PendingClip>> = combine(exerciseRows, pendingClipRepository.clips) { rows, clips ->
        val setIds = rows.flatMap { row -> row.sets.map { it.id } }.toSet()
        clips.mapNotNull { clip -> clip.setLogId?.takeIf { it in setIds }?.let { it to clip } }.toMap()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    init {
        if (isJustFinished && savedStateHandle.get<Boolean>(PR_PAGE_DONE) != true) {
            _uiState.update { it.copy(prStep = PrStep.Looking) }
            viewModelScope.launch {
                val prs = chapter.filterNotNull().first().prs
                if (prs.isEmpty()) closePrPage() else _uiState.update { it.copy(prStep = PrStep.Page(prs)) }
                oneDrop.take(hasPr = prs.isNotEmpty())?.let(dropPlayer::play)
            }
        }
        if (isJustFinished && savedStateHandle.get<Boolean>(RANK_TAKEN) != true) viewModelScope.launch {
            val rank = newStageUseCase.takeRank()
            savedStateHandle[RANK_TAKEN] = true
            savedStateHandle[NEW_RANK] = rank?.key
            _uiState.update { it.copy(newRank = rank) }
        }
        sessionRepository.getSessionById(sessionId)
            .combine(getEvolutionStageUseCase.execute()) { session, powerLevel -> session to powerLevel }
            .onEach { (session, powerLevel) ->
                _uiState.update { current ->
                    current.copy(
                        session = session,
                        powerLevel = powerLevel,
                        isLoading = session == null,
                        titleInput = if (current.isLoading) session?.title.orEmpty() else current.titleInput,
                        noteInput = if (current.isLoading) session?.notes.orEmpty() else current.noteInput
                    )
                }
            }
            .launchIn(viewModelScope)
        @OptIn(FlowPreview::class)
        val typed = _uiState.map { it.titleInput to it.noteInput }.distinctUntilChanged().debounce(TYPING_PAUSE_MS)
        typed
            .onEach { saveNameAndNote() }
            .launchIn(viewModelScope)
    }

    fun onPrPageDone() {
        dropPlayer.fadeOut()
        closePrPage()
    }

    /** The panel of a new rank never starts while the bar still falls. */
    suspend fun awaitRankTurn() {
        withTimeoutOrNull(RANK_LONGEST_WAIT_MS) {
            delay(RANK_WAIT_MS)
            dropPlayer.awaitSilence()
        }
    }

    fun onRankStart() {
        savedStateHandle[RANK_PLAYED] = true
        rankSound.getReady()
    }

    fun onRankSound() = rankSound.start()

    /** Another app, the phone locked, or another screen on top; not when the phone is turned. */
    fun onLeave() {
        oneDrop.giveUp()
        dropPlayer.fadeOut()
    }

    /** Only once: a set changed later never brings the page back. */
    private fun closePrPage() {
        savedStateHandle[PR_PAGE_DONE] = true
        _uiState.update { it.copy(prStep = PrStep.Done) }
    }

    fun onTitleChange(title: String) { _uiState.update { it.copy(titleInput = title) } }

    fun onNoteChange(note: String) { _uiState.update { it.copy(noteInput = note) } }

    /** kg and reps typed in a cell that still has the cursor: set id → what will be saved. */
    private val typedSets = LinkedHashMap<Long, TypedSet>()

    /** null = the cells show again what is saved. */
    fun onTypeSet(setLogId: Long, typed: TypedSet?) {
        if (typed == null) typedSets.remove(setLogId) else typedSets[setLogId] = typed
    }

    private suspend fun saveTypedSets() {
        val typed = typedSets.toMap()
        typedSets.clear()
        // Also when the screen closes in the same moment.
        withContext(NonCancellable) {
            typed.forEach { (setLogId, set) -> sessionRepository.updateSet(sessionId, setLogId, set.weightKg, set.reps, set.isFailure) }
        }
        if (typed.isEmpty()) return
        // The share card and a template are made from the state, so it has to have the new numbers too.
        withTimeoutOrNull(STATE_WAIT_MS) {
            _uiState.first { typed.isIn(it.session) }
            chapter.first { typed.isIn(it?.session) }
        }
    }

    private fun Map<Long, TypedSet>.isIn(session: WorkoutSession?): Boolean {
        val sets = session?.exerciseLogs.orEmpty().flatMap { it.sets }.associateBy { it.id }
        return all { (id, typed) -> sets[id]?.let { it.weightKg == typed.weightKg && it.reps == typed.reps } ?: true }
    }

    /** Runs [action] when everything typed is saved; also used with nothing to do when the screen goes away. */
    fun afterSaving(action: () -> Unit = {}) {
        viewModelScope.launch {
            saveTypedSets()
            action()
        }
    }

    fun onChangeTimes(startMs: Long, endMs: Long) {
        viewModelScope.launch { changeWorkoutTimesUseCase.execute(sessionId = sessionId, startMs = startMs, endMs = endMs) }
    }

    private suspend fun saveNameAndNote() {
        val state = _uiState.value
        val session = state.session ?: return
        val title = state.titleInput.trim()
        val note = state.noteInput.trim()
        if (title != session.title || note != session.notes) sessionRepository.updateNameAndNote(sessionId, title, note)
    }

    /** After a workout that was just finished Back does the same as Done. */
    fun onBack() {
        if (isJustFinished) return onDone()
        if (leaving != null) return
        leaving = viewModelScope.launch {
            saveTypedSets()
            saveNameAndNote()
            _uiState.update { it.copy(isClosed = true) }
        }
    }

    /** Once only: a second tap would find the new stage already taken. */
    fun onDone() {
        if (leaving != null) return
        leaving = viewModelScope.launch {
            saveTypedSets()
            saveNameAndNote()
            val newStage = if (isJustFinished) newStageUseCase.takeStep() else null
            _uiState.update { it.copy(isDone = true, newStage = newStage) }
        }
    }

    fun onSaveAsTemplate() {
        if (_uiState.value.isTemplateSaved) return
        viewModelScope.launch {
            saveTypedSets()
            val session = _uiState.value.session ?: return@launch
            val name = _uiState.value.titleInput.trim().ifBlank {
                val cal = Calendar.getInstance().apply { timeInMillis = session.dateMs }
                "Workout ${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
            }
            templateRepository.saveTemplate(
                name = name,
                exercises = session.exerciseLogs
                    .sortedBy { it.orderIndex }
                    .map { log -> TemplateExercise(log.exercise.id, sets = log.sets.map { it.toTemplateSet() }, supersetGroup = log.supersetGroup) }
            )
            _uiState.update { it.copy(isTemplateSaved = true) }
        }
    }

    fun onSharePr(bitmap: Bitmap) {
        viewModelScope.launch { sessionShareImageSaver.share(bitmap, fileName = "zudon-pr-$sessionId.png") }
    }

    fun onShare(bitmap: Bitmap) {
        val session = _uiState.value.session ?: return
        viewModelScope.launch {
            sessionShareImageSaver.share(bitmap, fileName = "zudon-session-${session.id}.png")
        }
    }

    fun onDeleteSession() {
        viewModelScope.launch {
            deleteSessionUseCase.execute(sessionId)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    fun onEditSet(setLogId: Long, weightKg: Double, reps: Int, isFailure: Boolean) {
        typedSets.remove(setLogId)
        viewModelScope.launch {
            sessionRepository.updateSet(sessionId, setLogId, weightKg, reps, isFailure)
        }
    }

    fun onDeleteSet(setLogId: Long) {
        typedSets.remove(setLogId)
        viewModelScope.launch {
            val clip = pendingClipRepository.clips.first().firstOrNull { it.setLogId == setLogId }
            sessionRepository.deleteSet(sessionId, setLogId)
            clip?.let { pendingClipRepository.delete(it.clip.fileName) } // the question before said so
        }
    }

    private companion object {
        const val TYPING_PAUSE_MS = 500L
        const val STATE_WAIT_MS = 2_000L
        const val PR_PAGE_DONE = "prPageDone"
        const val DROP_DONE = "dropDone"
        const val RANK_TAKEN = "rankTaken"
        const val NEW_RANK = "newRank"
        const val RANK_PLAYED = "rankPlayed"
        const val RANK_WAIT_MS = 600L
        const val RANK_LONGEST_WAIT_MS = 3_000L
    }
}
