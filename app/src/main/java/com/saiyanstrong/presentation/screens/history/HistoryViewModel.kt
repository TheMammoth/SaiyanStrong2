package com.saiyanstrong.presentation.screens.history

import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.saiyanstrong.domain.repository.BarPathRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.usecase.DeleteSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

sealed class HistoryItem {
    data class MonthHeader(val label: String, val count: Int, val volumeKg: Double = 0.0) : HistoryItem()
    data class SessionCard(val session: WorkoutSession, val prCount: Int, val hasVideo: Boolean = false, val programDay: String? = null) : HistoryItem()
}

data class HistoryUiState(
    val items: List<HistoryItem> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val deleteSessionUseCase: DeleteSessionUseCase,
    private val barPathRepository: BarPathRepository,
    programRepository: ProgramRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val sessionsWithVideo = sessionRepository.getAllSessions()
        .flatMapLatest { sessions ->
            val setToSession = sessions.flatMap { s -> s.exerciseLogs.flatMap { log -> log.sets.map { it.id to s.id } } }.toMap()
            barPathRepository.getAnalysisSummariesForSets(setToSession.keys.toList())
                .map { bySet -> bySet.keys.mapNotNull { setToSession[it] }.toSet() }
        }

    init {
        combine(
            sessionRepository.getAllSessions(), sessionsWithVideo.onStart { emit(emptySet()) }, programRepository.getDayPositions()
        ) { sessions, video, programDays ->
            HistoryUiState(items = buildHistoryItems(sessions, video, programDays), isLoading = false)
        }
            .onEach { _uiState.value = it }
            .launchIn(viewModelScope)
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch { deleteSessionUseCase.execute(sessionId) }
    }

    private fun buildHistoryItems(sessions: List<WorkoutSession>, withVideo: Set<Long>, programDays: Map<Long, ProgramPosition>): List<HistoryItem> {
        val sorted = sessions.sortedByDescending { it.dateMs }
        val grouped = sorted.groupBy { session ->
            val cal = Calendar.getInstance().apply { timeInMillis = session.dateMs }
            "${cal.get(Calendar.YEAR)}_${cal.get(Calendar.MONTH)}"
        }
        val result = mutableListOf<HistoryItem>()
        grouped.forEach { (_, groupSessions) ->
            val cal = Calendar.getInstance().apply { timeInMillis = groupSessions.first().dateMs }
            val monthName = MONTH_NAMES[cal.get(Calendar.MONTH)]
            val year = cal.get(Calendar.YEAR)
            result += HistoryItem.MonthHeader("$monthName $year", groupSessions.size, groupSessions.sumOf { it.totalVolumeKg })
            groupSessions.forEach { session ->
                result += HistoryItem.SessionCard(
                    session = session,
                    prCount = computePrCount(session, sessions),
                    hasVideo = session.id in withVideo,
                    programDay = programDays[session.programDayId]?.label
                )
            }
        }
        return result
    }

    private fun computePrCount(session: WorkoutSession, allSessions: List<WorkoutSession>): Int {
        val olderSessions = allSessions.filter { it.dateMs < session.dateMs }
        return session.exerciseLogs.count { exerciseLog ->
            val sessionBest = exerciseLog.sets.maxOfOrNull { s ->
                if (s.reps == 1) s.weightKg else s.weightKg * (1.0 + s.reps / 30.0)
            } ?: return@count false
            val historicalBest = olderSessions
                .flatMap { s -> s.exerciseLogs.filter { it.exercise.id == exerciseLog.exercise.id } }
                .flatMap { it.sets }
                .maxOfOrNull { s -> if (s.reps == 1) s.weightKg else s.weightKg * (1.0 + s.reps / 30.0) }
                ?: 0.0
            sessionBest > historicalBest
        }
    }

    companion object {
        private val MONTH_NAMES = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
    }
}
