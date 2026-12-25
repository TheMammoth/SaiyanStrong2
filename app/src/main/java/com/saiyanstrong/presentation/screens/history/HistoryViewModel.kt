package com.saiyanstrong.presentation.screens.history

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.saiyanstrong.domain.repository.BarPathRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import javax.inject.Inject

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
            HistoryUiState(items = buildHistoryItems(sessions, video, programDays.mapValues { it.value.label }), isLoading = false)
        }
            .flowOn(Dispatchers.Default)
            .onEach { _uiState.value = it }
            .launchIn(viewModelScope)
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch { deleteSessionUseCase.execute(sessionId) }
    }
}
