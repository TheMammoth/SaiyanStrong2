package com.saiyanstrong.presentation.theme

import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.model.Appearance
import com.saiyanstrong.domain.model.ExerciseDrawings
import com.saiyanstrong.domain.repository.ExerciseDrawingRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.usecase.GetEvolutionStageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Feeds the Look settings and the user's stage to [SaiyanTheme], and the drawings of the exercises to every screen. */
@HiltViewModel
class ThemeViewModel @Inject constructor(
    getEvolutionStageUseCase: GetEvolutionStageUseCase, userRepository: UserRepository, exerciseDrawingRepository: ExerciseDrawingRepository
) : ViewModel() {
    /** null = still loading, or the file is broken. */
    val exerciseDrawings: StateFlow<ExerciseDrawings?> = flow { emit(exerciseDrawingRepository.get()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** null = not read yet: nothing is drawn, so the app never flashes in the wrong edition. */
    val appearance: StateFlow<Appearance?> = userRepository.getAppearance()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val stage: StateFlow<SaiyanStage?> = getEvolutionStageUseCase.execute()
        .map { it.stage }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
