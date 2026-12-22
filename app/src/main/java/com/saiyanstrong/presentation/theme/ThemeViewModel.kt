package com.saiyanstrong.presentation.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.usecase.GetEvolutionStageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Feeds the user's current Saiyan stage to [SaiyanTheme] so the accent follows it. */
@HiltViewModel
class ThemeViewModel @Inject constructor(getEvolutionStageUseCase: GetEvolutionStageUseCase) : ViewModel() {
    val stage: StateFlow<SaiyanStage?> = getEvolutionStageUseCase.execute()
        .map { it.stage }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
