package com.saiyanstrong.presentation.screens.home

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.domain.model.AppUpdate
import com.saiyanstrong.domain.model.BodyWeightLog
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.repository.BuiltInProgramRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.BarPathQuota
import com.saiyanstrong.domain.usecase.CheckForUpdateUseCase
import com.saiyanstrong.domain.usecase.EstimateOneRepMaxUseCase
import com.saiyanstrong.domain.usecase.GetBarPathQuotaUseCase
import com.saiyanstrong.domain.usecase.GetEvolutionStageUseCase
import com.saiyanstrong.domain.usecase.GetWorkContextUseCase
import com.saiyanstrong.domain.usecase.NewStageUseCase
import com.saiyanstrong.domain.util.TrainingWeek
import com.saiyanstrong.domain.util.WorkContext
import com.saiyanstrong.domain.util.WorkSummary
import com.saiyanstrong.domain.util.isNoInternet
import com.saiyanstrong.util.UpdateInstaller
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class LiftStat(
    val label: String,       // SQ / BP / DL
    val bestE1RmKg: Double,
    val spark: List<Double>  // per-session best e1RM, oldest → newest
)

data class DashboardStats(
    val streakWeeks: Int = 0,
    val bigThree: List<LiftStat> = emptyList(),
    val heat: List<Int> = emptyList()  // sessions per week, oldest → newest (12 weeks)
)

/** Decides which start Home shows: the first day, a program's day or a free workout. */
data class HomeStart(val hasWorkouts: Boolean, val hasProgram: Boolean)

/** [score] null = no bodyweight or none of the three lifts logged. */
data class Dots(val score: Double?)

// DOTS polynomial coefficients (denominator = a + b·x + c·x² + d·x³ + e·x⁴, x = bodyweight kg)
private val DOTS_MALE   = doubleArrayOf(-307.75076, 24.0900756, -0.1918759221, 0.0007391293, -0.000001093)
private val DOTS_FEMALE = doubleArrayOf(-57.96288, 13.6175032, -0.1126655495, 0.0005158568, -0.0000010706)

data class WeekStats(
    val sessions: Int = 0,
    val volumeKg: Double = 0.0,
    /** Null when no set could be calculated. */
    val workKj: Double? = null,
    val workEstimated: Boolean = false,
    val topLiftKg: Double = 0.0,
    val topLiftName: String = ""
)

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(val percent: Int) : UpdateDownloadState()
    data class Ready(val uri: Uri) : UpdateDownloadState()
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    getEvolutionStageUseCase: GetEvolutionStageUseCase,
    sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
    private val checkForUpdateUseCase: CheckForUpdateUseCase,
    private val updateInstaller: UpdateInstaller,
    private val estimateOneRepMaxUseCase: EstimateOneRepMaxUseCase,
    exerciseRepository: ExerciseRepository,
    getBarPathQuotaUseCase: GetBarPathQuotaUseCase,
    getWorkContextUseCase: GetWorkContextUseCase,
    programRepository: ProgramRepository,
    private val builtInProgramRepository: BuiltInProgramRepository,
    newStageUseCase: NewStageUseCase
) : ViewModel() {

    val exercises: StateFlow<List<Exercise>> = exerciseRepository.getAllExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val exerciseUsage: StateFlow<Map<Int, ExerciseUsage>> = exerciseRepository.getExerciseUsage()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val barPathQuota: StateFlow<BarPathQuota> = getBarPathQuotaUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BarPathQuota(0, isUnlimited = false))

    val powerLevel: StateFlow<PowerLevel?> = getEvolutionStageUseCase.execute()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val allSessions: Flow<List<WorkoutSession>> = sessionRepository.getAllSessions()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    // Null = still loading, for all of these: Home shows "…" then, never a 0 that jumps.

    val start: StateFlow<HomeStart?> = combine(allSessions, programRepository.getActiveProgram()) { sessions, program ->
        HomeStart(hasWorkouts = sessions.isNotEmpty(), hasProgram = program != null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** For the first day only, else empty. */
    val starterPrograms: StateFlow<List<BuiltInProgram>> = start
        .map { start ->
            if (start == null || start.hasWorkouts || start.hasProgram) emptyList()
            else builtInProgramRepository.getPrograms().filter { it.key in STARTER_PROGRAMS }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dashboardStats: StateFlow<DashboardStats?> = allSessions
        .map { sessions -> computeDashboard(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val thisWeekStats: StateFlow<WeekStats?> = combine(allSessions, getWorkContextUseCase.execute()) { sessions, context ->
        computeWeekStats(sessions, context)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Newest first, as stored
    val bodyWeightLogs: StateFlow<List<BodyWeightLog>> = userRepository.getBodyWeightLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dots: StateFlow<Dots?> = combine(
        allSessions,
        userRepository.getBodyWeightLogs(),
        userRepository.getUseFemaleDotsFormula()
    ) { sessions, weights, useFemale ->
        Dots(computeDots(sessions, weights.firstOrNull()?.weightKg, useFemale))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onLogBodyWeight(weightKg: Double) {
        if (weightKg <= 0.0) return
        viewModelScope.launch { userRepository.logBodyWeight(weightKg) }
    }

    private fun computeDots(
        sessions: List<WorkoutSession>,
        bodyWeightKg: Double?,
        useFemale: Boolean
    ): Double? {
        if (bodyWeightKg == null || bodyWeightKg < 20.0) return null

        val total = LIFT_LABELS.sumOf { label -> bestE1RmForLift(sessions, label) }
        if (total <= 0.0) return null

        val c = if (useFemale) DOTS_FEMALE else DOTS_MALE
        val x = bodyWeightKg
        val denominator = c[0] + c[1] * x + c[2] * x * x + c[3] * x * x * x + c[4] * x * x * x * x
        if (denominator <= 0.0) return null
        return total * 500.0 / denominator
    }

    private val _updateAvailable = MutableStateFlow<AppUpdate?>(null)
    val updateAvailable: StateFlow<AppUpdate?> = _updateAvailable.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    private val _updateStatus = MutableStateFlow("checking…")
    val updateStatus: StateFlow<String> = _updateStatus.asStateFlow()

    init {
        checkForUpdate()
        viewModelScope.launch { newStageUseCase.startRemembering() }
    }

    fun canInstallPackages(): Boolean = updateInstaller.canInstallPackages()

    fun retryUpdateCheck() { checkForUpdate() }

    fun onDownloadUpdate() {
        val update = _updateAvailable.value ?: return
        if (_downloadState.value is UpdateDownloadState.Downloading) return
        _downloadState.value = UpdateDownloadState.Downloading(0)
        viewModelScope.launch {
            val download = updateInstaller.downloadToCache(update) { percent ->
                _downloadState.value = UpdateDownloadState.Downloading(percent)
            }
            download.onSuccess { uri ->
                _downloadState.value = UpdateDownloadState.Ready(uri)
            }.onFailure { e ->
                _downloadState.value = UpdateDownloadState.Idle
                _updateStatus.value = if (e.isNoInternet()) "download failed, no internet" else "download failed"
            }
        }
    }

    fun onDismissUpdate() {
        viewModelScope.launch {
            _updateAvailable.value?.let { userRepository.saveDismissedUpdateVersion(it.tagName) }
            _updateAvailable.value = null
        }
    }

    fun onInstallConsumed() { _downloadState.value = UpdateDownloadState.Idle }

    private fun checkForUpdate() {
        // Play Store policy forbids self-updating apps — this whole surface stays dark
        // on that flavor and Play's own update mechanism takes over instead.
        if (BuildConfig.DISTRIBUTION != "github") return
        viewModelScope.launch {
            _updateStatus.value = "checking…"
            val dismissed = userRepository.getLastDismissedUpdateVersion().first()
            val retryDelaysMs = listOf(0L, 5_000L, 15_000L)
            var isOffline = false
            for ((attempt, delayMs) in retryDelaysMs.withIndex()) {
                if (delayMs > 0L) delay(delayMs)
                _updateStatus.value = "try ${attempt + 1}/3…"
                try {
                    val result = checkForUpdateUseCase.execute(BuildConfig.VERSION_NAME)
                    if (result != null) {
                        if (result.tagName != dismissed) {
                            _updateAvailable.value = result
                            _updateStatus.value = "update ready: ${result.tagName}"
                        } else {
                            _updateStatus.value = "up to date (v${BuildConfig.VERSION_NAME})"
                        }
                        return@launch
                    }
                    _updateStatus.value = "up to date (v${BuildConfig.VERSION_NAME})"
                    return@launch
                } catch (e: Exception) {
                    isOffline = e.isNoInternet()
                }
            }
            _updateStatus.value = if (isOffline) "check failed, no internet" else "check failed"
        }
    }

    private fun computeWeekStats(sessions: List<WorkoutSession>, workContext: WorkContext): WeekStats {
        val week = TrainingWeek.of(System.currentTimeMillis())
        val thisSessions = sessions.filter { it.dateMs in week }
        if (thisSessions.isEmpty()) return WeekStats()

        var topLiftKg = 0.0
        var topLiftName = ""
        thisSessions.forEach { session ->
            session.exerciseLogs.forEach { log ->
                val best = log.sets.maxOfOrNull { it.weightKg } ?: 0.0
                if (best > topLiftKg) { topLiftKg = best; topLiftName = log.exercise.name }
            }
        }
        val work = WorkSummary.of(thisSessions.flatMap { it.exerciseLogs }, workContext)
        return WeekStats(
            workKj = work.kilojoules,
            workEstimated = work.estimated,
            sessions = thisSessions.size,
            volumeKg = thisSessions.sumOf { it.totalVolumeKg },
            topLiftKg = topLiftKg,
            topLiftName = topLiftName
        )
    }

    private fun weekStartMs(weeksAgo: Int): Long = Calendar.getInstance().apply {
        add(Calendar.WEEK_OF_YEAR, -weeksAgo)
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun sessionsInWeek(sessionDates: List<Long>, weeksAgo: Int): Int {
        val start = weekStartMs(weeksAgo)
        val end = start + 7L * 24 * 60 * 60 * 1000
        return sessionDates.count { it >= start && it < end }
    }

    private fun computeDashboard(sessions: List<WorkoutSession>): DashboardStats {
        val dates = sessions.map { it.dateMs }

        val heat = (11 downTo 0).map { weeksAgo -> sessionsInWeek(dates, weeksAgo) }

        // Streak: consecutive weeks with ≥1 session; an empty current week doesn't break it yet
        var weeksAgo = if (sessionsInWeek(dates, 0) == 0) 1 else 0
        var streak = 0
        while (weeksAgo < 104 && sessionsInWeek(dates, weeksAgo) > 0) {
            streak++
            weeksAgo++
        }

        val bigThree = LIFT_LABELS.map { label ->
            val perSessionBests = sessions
                .sortedBy { it.dateMs }
                .mapNotNull { session ->
                    session.exerciseLogs
                        .filter { matchesLift(label, it.exercise.name) }
                        .flatMap { it.sets }
                        .maxOfOrNull { estimateOneRepMaxUseCase.execute(it.weightKg, it.reps) }
                }
            LiftStat(
                label = label,
                bestE1RmKg = perSessionBests.maxOrNull() ?: 0.0,
                spark = perSessionBests.takeLast(10)
            )
        }

        return DashboardStats(streakWeeks = streak, bigThree = bigThree, heat = heat)
    }

    private fun bestE1RmForLift(sessions: List<WorkoutSession>, label: String): Double =
        sessions.maxOfOrNull { session ->
            session.exerciseLogs
                .filter { matchesLift(label, it.exercise.name) }
                .flatMap { it.sets }
                .maxOfOrNull { estimateOneRepMaxUseCase.execute(it.weightKg, it.reps) } ?: 0.0
        } ?: 0.0

    private fun matchesLift(label: String, name: String): Boolean = when (label) {
        "SQ" -> name.contains("Squat", ignoreCase = true) && name.contains("Barbell", ignoreCase = true)
        "BP" -> name.contains("Bench Press", ignoreCase = true) && name.contains("Barbell", ignoreCase = true)
        else -> name.contains("Deadlift", ignoreCase = true) &&
            !name.contains("Romanian", ignoreCase = true) &&
            !name.contains("Stiff", ignoreCase = true)
    }

    companion object {
        private val LIFT_LABELS = listOf("SQ", "BP", "DL")
        /** Keys in `programs/library.json`. */
        private val STARTER_PROGRAMS = setOf("first_steps", "powerlifting_block")
    }
}
