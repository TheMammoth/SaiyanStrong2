package com.saiyanstrong.presentation.screens.week

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.usecase.GetWorkContextUseCase
import com.saiyanstrong.domain.util.TrainingWeek
import com.saiyanstrong.domain.util.WorkSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class WeekUiState(
    val week: TrainingWeek,
    val weeksAgo: Int,
    val sessions: Int,
    val summary: WorkSummary,
    /** There are workouts before this week. */
    val hasEarlier: Boolean
)

@HiltViewModel
class WeekViewModel @Inject constructor(
    sessionRepository: SessionRepository,
    getWorkContextUseCase: GetWorkContextUseCase
) : ViewModel() {

    private val weeksAgo = MutableStateFlow(0)

    /** Null while loading. */
    val uiState: StateFlow<WeekUiState?> = combine(
        sessionRepository.getAllSessions(), getWorkContextUseCase.execute(), weeksAgo
    ) { sessions, context, back ->
        val week = TrainingWeek.of(System.currentTimeMillis(), back)
        val inWeek = sessions.filter { it.dateMs in week }
        WeekUiState(
            week = week,
            weeksAgo = back,
            sessions = inWeek.size,
            summary = WorkSummary.of(inWeek.flatMap { it.exerciseLogs }, context),
            hasEarlier = sessions.any { it.dateMs < week.startMs }
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onEarlier() { if (uiState.value?.hasEarlier == true) weeksAgo.update { it + 1 } }
    fun onLater() { weeksAgo.update { (it - 1).coerceAtLeast(0) } }
}
