package com.zudon.app.presentation.screens.stage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.LevelProgress
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.usecase.GetLevelProgressUseCase
import com.zudon.app.domain.usecase.NewStageUseCase
import com.zudon.app.domain.util.StageStep
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class LevelsViewModel @Inject constructor(
    getLevelProgressUseCase: GetLevelProgressUseCase,
    private val newStageUseCase: NewStageUseCase
) : ViewModel() {
    /** Null while loading. */
    val uiState: StateFlow<LevelProgress?> = getLevelProgressUseCase.execute()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** What a tap on [stage] shows; null = nothing. */
    fun replayOf(stage: ZudonStage): StageStep? = newStageUseCase.replayOf(stage)
}
