package com.saiyanstrong.presentation.screens.biomechanics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.domain.model.ArchetypeAnimation
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.model.NodePosition
import com.saiyanstrong.domain.usecase.GetArchetypeComparisonUseCase
import com.saiyanstrong.domain.usecase.GetMyStickmanUseCase
import com.saiyanstrong.domain.util.BodyMotion
import kotlinx.coroutines.flow.first
import com.saiyanstrong.domain.util.StickmanInterpolator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Backs both compare entry points (spec Screen 4) with one screen/ViewModel — a 2-up compare
 * from the visualizer, or the 4-up "Compare all four" from archetype selection — differing
 * only in how many archetypes the nav route passes in. */
@HiltViewModel
class BiomechanicsCompareViewModel @Inject constructor(
    private val getArchetypeComparisonUseCase: GetArchetypeComparisonUseCase,
    private val getMyStickmanUseCase: GetMyStickmanUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    data class CompareEntry(
        val archetype: Archetype,
        val nodes: List<NodePosition>
    )

    data class UiState(
        val entries: List<CompareEntry> = emptyList(),
        val isLoading: Boolean = true,
        val sliderProgress: Float = 0f,
        /** "Me" is compared with one build at a time: the ones to choose from (empty otherwise). */
        val choices: List<Archetype> = emptyList(),
        val choice: Archetype? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var archetypes = checkNotNull(savedStateHandle.get<String>("archetypes"))
        .split(",").map { Archetype.valueOf(it) }
    private val lift = LiftType.valueOf(checkNotNull(savedStateHandle.get<String>("lift")))
    private var animations = emptyList<ArchetypeAnimation>()
    private var myMotion: BodyMotion? = null

    init {
        viewModelScope.launch {
            if (Archetype.ME in archetypes) {
                myMotion = getMyStickmanUseCase.execute(lift).first()?.motion
                _uiState.update { it.copy(choices = Archetype.FIXED, choice = archetypes.firstOrNull { a -> a != Archetype.ME }) }
            }
            load()
        }
    }

    fun onChoice(archetype: Archetype) {
        archetypes = listOf(Archetype.ME, archetype)
        _uiState.update { it.copy(choice = archetype) }
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        animations = getArchetypeComparisonUseCase.execute(archetypes.filter { it != Archetype.ME }, lift)
        _uiState.update { it.copy(isLoading = false) }
        onSliderChanged(_uiState.value.sliderProgress)
    }

    fun onSliderChanged(progress: Float) {
        val me = myMotion?.let { CompareEntry(Archetype.ME, it.nodesAt(progress)) }
        val entries = listOfNotNull(me) + animations.map { animation ->
            CompareEntry(
                animation.archetype,
                StickmanInterpolator.interpolate(animation.keyframes, animation.limbRatios, progress, lift)
            )
        }
        _uiState.update { it.copy(entries = entries, sliderProgress = progress) }
    }
}
