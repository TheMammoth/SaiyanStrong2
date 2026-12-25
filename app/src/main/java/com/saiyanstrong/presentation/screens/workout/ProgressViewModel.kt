package com.saiyanstrong.presentation.screens.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.usecase.EstimateOneRepMaxUseCase
import com.saiyanstrong.presentation.screens.exercises.EarlierTime
import com.saiyanstrong.presentation.screens.exercises.ExerciseProgress
import com.saiyanstrong.presentation.screens.exercises.lastTimes
import com.saiyanstrong.presentation.screens.exercises.progressOf
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal data class ProgressUiState(val exerciseId: Int, val progress: ExerciseProgress, val lastTimes: List<EarlierTime>)

/** The progress of one exercise, for the sheet in a running workout. Its own sets come in when the workout is finished. */
@HiltViewModel
internal class ProgressViewModel @Inject constructor(
    sessionRepository: SessionRepository, estimateOneRepMaxUseCase: EstimateOneRepMaxUseCase
) : ViewModel() {

    private val exerciseId = MutableStateFlow<Int?>(null)

    /** null = still loading. Can be of the exercise before for a moment. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ProgressUiState?> = exerciseId.filterNotNull().flatMapLatest { id ->
        sessionRepository.getExerciseHistory(id).map { history ->
            ProgressUiState(id, progressOf(history, estimateOneRepMaxUseCase::execute), lastTimes(history))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onShow(exerciseId: Int) {
        this.exerciseId.value = exerciseId
    }
}
