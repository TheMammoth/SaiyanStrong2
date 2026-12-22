package com.saiyanstrong.presentation.screens.recaps

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.MilestoneStatus
import com.saiyanstrong.domain.model.Recap
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.GetRecapsUseCase
import com.saiyanstrong.domain.usecase.RecapSummary
import com.saiyanstrong.util.SessionShareImageSaver
import android.graphics.Bitmap
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecapsUiState(
    val weekly: List<RecapSummary> = emptyList(),
    val monthly: List<RecapSummary> = emptyList(),
    val milestones: List<MilestoneStatus> = emptyList(),
    val loading: Boolean = true,
)

@HiltViewModel
class RecapsViewModel @Inject constructor(
    private val getRecapsUseCase: GetRecapsUseCase,
    private val userRepository: UserRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(RecapsUiState())
    val uiState: StateFlow<RecapsUiState> = _uiState.asStateFlow()

    val notificationsOn: StateFlow<Boolean> = userRepository.getRecapNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    init {
        viewModelScope.launch {
            val weekly = runCatching { getRecapsUseCase.summaries(RecapKind.WEEK) }.getOrDefault(emptyList())
            val monthly = runCatching { getRecapsUseCase.summaries(RecapKind.MONTH) }.getOrDefault(emptyList())
            val milestones = runCatching { getRecapsUseCase.milestones() }.getOrDefault(emptyList())
            _uiState.value = RecapsUiState(weekly, monthly, milestones, loading = false)
        }
    }
}

@HiltViewModel
class RecapViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getRecapsUseCase: GetRecapsUseCase,
    private val shareImageSaver: SessionShareImageSaver,
) : ViewModel() {
    private val kind = RecapKind.entries.firstOrNull { it.name == savedStateHandle.get<String>("kind") } ?: RecapKind.WEEK
    private val startMs: Long = savedStateHandle.get<Long>("startMs") ?: 0L

    private val _recap = MutableStateFlow<Recap?>(null)
    val recap: StateFlow<Recap?> = _recap.asStateFlow()
    private val _missing = MutableStateFlow(false)
    val missing: StateFlow<Boolean> = _missing.asStateFlow()

    init {
        viewModelScope.launch {
            val r = runCatching { getRecapsUseCase.recap(kind, startMs) }.getOrNull()
            _recap.value = r
            _missing.value = r == null
        }
    }

    fun onShare(bitmap: Bitmap) {
        viewModelScope.launch { runCatching { shareImageSaver.share(bitmap, "saiyanstrong-recap.png") } }
    }
}
