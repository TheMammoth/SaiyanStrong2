package com.zudon.app.presentation.theme

import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.model.Appearance
import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.repository.ExerciseDrawingRepository
import com.zudon.app.domain.util.ManFigure
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.usecase.GetEvolutionStageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Feeds the Look settings and the user's stage to [ZudonTheme], and the drawings of the exercises and of the man to every screen. */
@HiltViewModel
class ThemeViewModel @Inject constructor(
    getEvolutionStageUseCase: GetEvolutionStageUseCase, userRepository: UserRepository, exerciseDrawingRepository: ExerciseDrawingRepository,
    biomechanicsRepository: BiomechanicsRepository
) : ViewModel() {
    /** null = still loading, or the file is broken. */
    val exerciseDrawings: StateFlow<ExerciseDrawings?> = flow { emit(exerciseDrawingRepository.get()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The man of Body mechanics. Read when the first picture of him is shown; null = still loading, or the file is broken. */
    val manFigure: StateFlow<ManFigure?> = flow { emit(biomechanicsRepository.getManFigure()) }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    /** null = not read yet: nothing is drawn, so the app never flashes in the wrong edition. */
    val appearance: StateFlow<Appearance?> = userRepository.getAppearance()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val stage: StateFlow<ZudonStage?> = getEvolutionStageUseCase.execute()
        .map { it.stage }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
