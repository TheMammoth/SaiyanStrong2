package com.zudon.app.presentation.screens.exercises

import com.zudon.app.domain.usecase.GetSpeedBasedE1rmUseCase
import com.zudon.app.domain.usecase.SpeedBasedE1rm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.repository.LiftStyleRepository
import com.zudon.app.domain.model.ExerciseMedia
import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.repository.BarPathRepository
import com.zudon.app.domain.repository.ExerciseMediaRepository
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.repository.TimestampedBarPathAnalysis
import com.zudon.app.domain.model.ExerciseRom
import com.zudon.app.domain.model.TapeRom
import com.zudon.app.domain.repository.ExerciseRomRepository
import com.zudon.app.domain.usecase.BarPathQuota
import com.zudon.app.domain.usecase.EstimateOneRepMaxUseCase
import com.zudon.app.domain.usecase.GetBarPathQuotaUseCase
import com.zudon.app.domain.usecase.ExerciseMax
import com.zudon.app.domain.usecase.GetExerciseMaxUseCase
import com.zudon.app.domain.usecase.GetExerciseMusclesUseCase
import com.zudon.app.domain.usecase.GetExerciseRomUseCase
import com.zudon.app.domain.usecase.GetWeakPointUseCase
import com.zudon.app.domain.usecase.exerciseId
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.StyledLift
import com.zudon.app.domain.util.SetPower
import com.zudon.app.domain.util.powerOf
import com.zudon.app.domain.util.strongest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChartPoint(
    val dateMs: Long,
    val value: Double
)

data class SessionHistoryGroup(
    val dateMs: Long,
    val sets: List<ExerciseSetHistory>
)

data class RepMaxRecord(
    val reps: Int,
    val weightKg: Double,
    val dateMs: Long,
    val estimatedOneRmKg: Double
)

data class ExerciseDetailUiState(
    val exercise: Exercise? = null,
    val bestWeightKg: Double = 0.0,
    val bestE1RmKg: Double = 0.0,
    val totalSets: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val maxSessionVolumeKg: Double = 0.0,
    val e1RmChart: List<ChartPoint> = emptyList(),
    val weightChart: List<ChartPoint> = emptyList(),
    val volumeChart: List<ChartPoint> = emptyList(),
    val velocityChart: List<ChartPoint> = emptyList(),
    val repMaxRecords: List<RepMaxRecord> = emptyList(),
    val sessionHistory: List<SessionHistoryGroup> = emptyList(),
    /** Set id → its average power; only sets with a video that counts. */
    val powerBySetId: Map<Long, SetPower> = emptyMap(),
    /** The set with the most power. */
    val bestPower: Pair<ExerciseSetHistory, SetPower>? = null
) {
    /** The heaviest single really lifted; null = none yet. */
    val bestSingle: RepMaxRecord? get() = repMaxRecords.firstOrNull { it.reps == 1 }
}

/**
 * Per session, the tracked (bar-path-recorded) set with the highest weight contributes its mean
 * concentric velocity — same "best of session" convention weightChart/e1RmChart already use.
 * Top-level so it's unit-testable without touching Hilt/ViewModel construction.
 */
internal fun buildVelocityChart(
    bySession: Map<Long, List<ExerciseSetHistory>>,
    barPathBySetId: Map<Long, BarPathAnalysis>
): List<ChartPoint> =
    bySession.values.mapNotNull { sets ->
        val tracked = sets.filter { barPathBySetId.containsKey(it.setLogId) }
        val best = tracked.maxByOrNull { it.weightKg } ?: return@mapNotNull null
        ChartPoint(best.dateMs, barPathBySetId.getValue(best.setLogId).meanConcentricVelocityMs)
    }.sortedBy { it.dateMs }

/** Freestanding (no set) analyses have no session to compete with — they just add their own point. */
internal fun mergeVelocityChart(setLinked: List<ChartPoint>, freestanding: List<TimestampedBarPathAnalysis>): List<ChartPoint> =
    (setLinked + freestanding.map { ChartPoint(it.createdAtMs, it.analysis.meanConcentricVelocityMs) })
        .sortedBy { it.dateMs }

/** The lifts whose weak point the app can find. */
private val WEAK_POINT_LIFTS = setOf(StyledLift.SQUAT, StyledLift.DEADLIFT, StyledLift.BENCH)

/** The CHARTS tab's speed-based e1RM card: the estimate plus the singles log's best for comparison. */
data class SpeedE1rmUi(val data: SpeedBasedE1rm, val singlesMaxKg: Double?, val note: String? = null)

@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
    private val barPathRepository: BarPathRepository,
    private val estimateOneRepMaxUseCase: EstimateOneRepMaxUseCase,
    private val exerciseMediaRepository: ExerciseMediaRepository,
    private val getSpeedBasedE1rmUseCase: GetSpeedBasedE1rmUseCase,
    private val exerciseRomRepository: ExerciseRomRepository,
    private val liftStyleRepository: LiftStyleRepository,
    private val getExerciseMusclesUseCase: GetExerciseMusclesUseCase,
    getExerciseRomUseCase: GetExerciseRomUseCase,
    getWeakPointUseCase: GetWeakPointUseCase,
    getExerciseMaxUseCase: GetExerciseMaxUseCase,
    getBarPathQuotaUseCase: GetBarPathQuotaUseCase,
) : ViewModel() {

    private val exerciseId: Int = checkNotNull(savedStateHandle["exerciseId"])

    private val _media = MutableStateFlow<ExerciseMedia?>(null)
    val media: StateFlow<ExerciseMedia?> = _media.asStateFlow()

    /** Which muscles work, with the figures of the map; null = still loading. */
    val muscles: StateFlow<ExerciseMuscles?> = flow {
        val used = getExerciseMusclesUseCase.execute(exerciseId)
        emit(ExerciseMuscles(used.main, used.helpers, used.map?.let(MuscleFigures::of)))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Lazily, null)

    /** Speed-based e1RM card (CHARTS tab); null for lifts without an MVT. */
    private val _speedE1rm = MutableStateFlow<SpeedE1rmUi?>(null)
    val speedE1rm: StateFlow<SpeedE1rmUi?> = _speedE1rm.asStateFlow()

    /** Header, charts, records, history and ROM show only this style; null = all (ROM: the normal one). */
    private val _styleFilter = MutableStateFlow<Long?>(null)
    val styleFilter: StateFlow<Long?> = _styleFilter.asStateFlow()

    /** Current range of motion; null while loading and for holds/carries (no card). */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val rom: StateFlow<ExerciseRom?> = _styleFilter.flatMapLatest { getExerciseRomUseCase.execute(exerciseId, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** For % and RPE targets; all styles count. */
    val max: StateFlow<ExerciseMax?> = getExerciseMaxUseCase.execute(exerciseId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onSetFixedMax(maxKg: Double?) { viewModelScope.launch { exerciseRepository.setFixedMaxKg(exerciseId, maxKg) } }

    val barPathQuota: StateFlow<BarPathQuota> = getBarPathQuotaUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BarPathQuota(0, isUnlimited = false))

    /** This lift's styles, removed ones included; empty for lifts without styles. */
    val styles: StateFlow<List<LiftStyle>> = liftStyleRepository.getAll()
        .map { it[exerciseId].orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Where heavy sets slow (squat, deadlift, bench); worked out again each time the screen opens. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val weakPoint: StateFlow<WeakPointUi?> =
        if (StyledLift.of(exerciseId) !in WEAK_POINT_LIFTS) MutableStateFlow(null)
        else combine(_styleFilter, liftStyleRepository.getAll()) { filter, all -> filter to all[exerciseId].orEmpty() }
            .flatMapLatest { (filter, styles) ->
                flow<WeakPointUi?> {
                    emit(null)
                    val ids = LiftStyle.sameSetupIds(styles, filter)
                    val lift = LiftType.entries.first { it.exerciseId == exerciseId }
                    val data = getWeakPointUseCase.execute(lift, filter, ids)
                    emit(WeakPointUi(data, setupNote(styles, filter, ids)))
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onStyleFilter(styleId: Long?) { _styleFilter.value = styleId }

    fun onSaveStyle(style: LiftStyle) { viewModelScope.launch { liftStyleRepository.save(style) } }

    fun onRemoveStyle(styleId: Long) {
        if (_styleFilter.value == styleId) _styleFilter.value = null
        viewModelScope.launch { liftStyleRepository.archive(styleId) }
    }

    fun onRestoreStyles() { viewModelScope.launch { liftStyleRepository.restoreRemoved(exerciseId) } }

    fun onSaveTapeRom(romCm: Double) {
        viewModelScope.launch {
            exerciseRomRepository.saveTapeRom(exerciseId, _styleFilter.value, TapeRom(romCm, System.currentTimeMillis()))
        }
    }

    fun onRemoveTapeRom() {
        val ids = LiftStyle.sameSetupIds(styles.value, _styleFilter.value)
        viewModelScope.launch { exerciseRomRepository.removeTapeRoms(exerciseId, ids) }
    }

    init {
        viewModelScope.launch {
            val exercise = exerciseRepository.getExerciseById(exerciseId).filterNotNull().first()
            _media.value = runCatching { exerciseMediaRepository.getMediaFor(exercise.name) }.getOrNull()
        }
        viewModelScope.launch {
            val exercise = exerciseRepository.getExerciseById(exerciseId).filterNotNull().first()
            combine(_styleFilter, liftStyleRepository.getAll()) { filter, all -> filter to all[exerciseId].orEmpty() }
                .collectLatest { (filter, styles) ->
                    // Only sets done the same way are comparable; lifts without styles use all sets.
                    val ids = LiftStyle.comparableIds(styles, filter)
                    val speed = runCatching { getSpeedBasedE1rmUseCase.execute(exerciseId, exercise.name, ids) }.getOrNull()
                    // The singles log: the heaviest logged single of this exercise.
                    val singlesMax = runCatching {
                        sessionRepository.getExerciseHistory(exerciseId).first()
                            .filter { it.reps == 1 && (ids == null || it.styleId in ids) }.maxOfOrNull { it.weightKg }
                    }.getOrNull()
                    val note = ids?.let { setupNote(styles, filter, it) }
                    _speedE1rm.value = speed?.let { SpeedE1rmUi(it, singlesMax, note) }
                }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ExerciseDetailUiState> = combine(
        exerciseRepository.getExerciseById(exerciseId),
        sessionRepository.getExerciseHistory(exerciseId),
        // With the style that sets and videos without one belong to.
        combine(_styleFilter, liftStyleRepository.getAll()) { filter, all ->
            filter to LiftStyle.withoutStyle(all[exerciseId].orEmpty())?.id
        }.distinctUntilChanged()
    ) { exercise, history, filter -> Triple(exercise, history, filter) }
        .flatMapLatest { (exercise, allHistory, filter) ->
            val (styleId, noStyleId) = filter
            val history = if (styleId == null) allHistory else allHistory.filter { (it.styleId ?: noStyleId) == styleId }
            combine(
                barPathRepository.getBarPathMetricsForSets(history.map { it.setLogId }),
                barPathRepository.getFreestandingAnalysesForExercise(exerciseId),
                barPathRepository.getAnalysisSummariesForSets(history.map { it.setLogId })
            ) { barPathBySetId, freestanding, videos ->
                val power = history.mapNotNull { set -> powerOf(videos[set.setLogId], set.weightKg)?.let { set.setLogId to it } }.toMap()
                // Analyses without a set have no style.
                buildState(exercise, history, barPathBySetId, if (styleId == null || styleId == noStyleId) freestanding else emptyList(), power)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExerciseDetailUiState())

    /** Which sets a card looks at: [ids] are the styles done the same way as [filter]. */
    private fun setupNote(styles: List<LiftStyle>, filter: Long?, ids: Set<Long?>): String? {
        val shared = styles.filter { it.id != filter && it.id in ids }.map { it.name }
        return when {
            filter == null && ids.size > 1 -> "Only sets done the usual way. Pick a style at the top to see its own."
            filter == null -> "Only sets without a style. Pick a style at the top to see its own."
            shared.isEmpty() -> null
            else -> "Includes ${shared.joinToString(", ")} (same settings)."
        }
    }

    private fun buildState(
        exercise: Exercise?,
        history: List<ExerciseSetHistory>,
        barPathBySetId: Map<Long, BarPathAnalysis>,
        freestandingBarPath: List<TimestampedBarPathAnalysis>,
        powerBySetId: Map<Long, SetPower>
    ): ExerciseDetailUiState {
        if (history.isEmpty()) {
            return ExerciseDetailUiState(
                exercise = exercise,
                velocityChart = mergeVelocityChart(emptyList(), freestandingBarPath)
            )
        }

        val bySession = history.groupBy { it.sessionId }

        val progress = progressOf(history, estimateOneRepMaxUseCase::execute)

        val weightChart = bySession.values.map { sets ->
            ChartPoint(sets.first().dateMs, sets.maxOf { it.weightKg })
        }.sortedBy { it.dateMs }

        val volumeChart = bySession.values.map { sets ->
            ChartPoint(sets.first().dateMs, sets.sumOf { it.weightKg * it.reps })
        }.sortedBy { it.dateMs }

        val sessionHistory = bySession.values
            .map { sets -> SessionHistoryGroup(dateMs = sets.first().dateMs, sets = sets) }
            .sortedByDescending { it.dateMs }

        val velocityChart = mergeVelocityChart(buildVelocityChart(bySession, barPathBySetId), freestandingBarPath)

        return ExerciseDetailUiState(
            exercise = exercise,
            bestWeightKg = progress.bestWeightKg,
            bestE1RmKg = progress.bestE1RmKg,
            totalSets = history.size,
            totalVolumeKg = history.sumOf { it.weightKg * it.reps },
            maxSessionVolumeKg = volumeChart.maxOf { it.value },
            e1RmChart = progress.e1RmChart,
            weightChart = weightChart,
            volumeChart = volumeChart,
            velocityChart = velocityChart,
            repMaxRecords = repRecordsOf(history, estimateOneRepMaxUseCase::execute),
            sessionHistory = sessionHistory,
            powerBySetId = powerBySetId,
            bestPower = history.strongest { powerBySetId[it.setLogId] }
        )
    }
}
