package com.zudon.app.presentation.screens.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.usecase.GetWorkoutMaxesUseCase
import com.zudon.app.domain.usecase.LiftMax
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** The 1RM of every exercise of the running workout. Read again only when its exercises change, not with every set. */
@HiltViewModel
class WorkoutMaxViewModel @Inject constructor(getWorkoutMaxesUseCase: GetWorkoutMaxesUseCase) : ViewModel() {

    private val exerciseIds = MutableStateFlow<Set<Int>>(emptySet())

    /** Exercise id → its max; no entry = still loading, or a hold or a carry. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val maxes: StateFlow<Map<Int, LiftMax>> = exerciseIds.flatMapLatest { getWorkoutMaxesUseCase.execute(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun onShow(exerciseIds: Set<Int>) {
        this.exerciseIds.value = exerciseIds
    }
}
