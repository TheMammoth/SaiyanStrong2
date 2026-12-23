package com.saiyanstrong.presentation.screens.biomechanics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.domain.model.ArchetypeInfo
import com.saiyanstrong.domain.model.BiomechanicsPhase
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.model.NodePosition
import com.saiyanstrong.domain.repository.BodyProfileRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.BodyLengths
import com.saiyanstrong.domain.util.BodyStickmanBuilder
import com.saiyanstrong.domain.usecase.GetArchetypeAnimationUseCase
import com.saiyanstrong.domain.usecase.GetArchetypeInfoListUseCase
import com.saiyanstrong.domain.util.StickmanKinematics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [UserRepository] is called directly for the two simple pass-through prefs (selected
 * archetype, disclaimer-shown) rather than through a dedicated use case each — same precedent
 * as [com.saiyanstrong.presentation.screens.session_complete.SessionCompleteViewModel]'s
 * onTitleChange/updateTitle. */
@HiltViewModel
class ArchetypeSelectionViewModel @Inject constructor(
    private val getArchetypeInfoListUseCase: GetArchetypeInfoListUseCase,
    private val getArchetypeAnimationUseCase: GetArchetypeAnimationUseCase,
    private val userRepository: UserRepository,
    bodyProfileRepository: BodyProfileRepository
) : ViewModel() {

    data class UiState(
        val archetypes: List<ArchetypeInfo> = emptyList(),
        val standingNodes: Map<Archetype, List<NodePosition>> = emptyMap(),
        val selectedArchetype: Archetype = Archetype.PROPORTIONAL,
        val isLoading: Boolean = true,
        val showDisclaimer: Boolean = false,
        /** No height saved yet, so "Me" can't be drawn. */
        val needsBodyProfile: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val infos = getArchetypeInfoListUseCase.execute()
            val standing = (Archetype.FIXED + Archetype.CUSTOM).associateWith { archetype ->
                val animation = getArchetypeAnimationUseCase.execute(archetype, LiftType.SQUAT)
                val standingAngles = animation.keyframes.first { it.phase == BiomechanicsPhase.STANDING }.angles
                StickmanKinematics.buildNodes(animation.limbRatios, standingAngles)
            }
            _uiState.update { it.copy(archetypes = infos, standingNodes = it.standingNodes + standing, isLoading = false) }
        }
        viewModelScope.launch {
            bodyProfileRepository.getLatest().collect { profile ->
                val nodes = profile?.let { BodyStickmanBuilder.standing(BodyLengths.from(it)) }.orEmpty()
                _uiState.update { it.copy(needsBodyProfile = profile == null, standingNodes = it.standingNodes + (Archetype.ME to nodes)) }
            }
        }
        viewModelScope.launch {
            userRepository.getSelectedArchetype().collect { archetype ->
                _uiState.update { it.copy(selectedArchetype = archetype) }
            }
        }
        viewModelScope.launch {
            val alreadyShown = userRepository.getBiomechanicsDisclaimerShown().first()
            if (!alreadyShown) _uiState.update { it.copy(showDisclaimer = true) }
        }
    }

    fun onArchetypeSelected(archetype: Archetype) {
        viewModelScope.launch { userRepository.setSelectedArchetype(archetype) }
    }

    fun onDisclaimerDismissed() {
        viewModelScope.launch { userRepository.setBiomechanicsDisclaimerShown(true) }
        _uiState.update { it.copy(showDisclaimer = false) }
    }
}
