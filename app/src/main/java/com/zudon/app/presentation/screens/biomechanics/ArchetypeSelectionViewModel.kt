package com.zudon.app.presentation.screens.biomechanics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.GetArchetypeInfoListUseCase
import com.zudon.app.domain.usecase.GetBuildMotionsUseCase
import com.zudon.app.domain.usecase.GetMyStickmanUseCase
import com.zudon.app.domain.util.BodyMotion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** [UserRepository] is called directly for the two simple pass-through prefs (selected
 * archetype, disclaimer-shown) rather than through a dedicated use case each — same precedent
 * as [com.zudon.app.presentation.screens.session_complete.SessionCompleteViewModel]'s
 * onTitleChange/updateTitle. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArchetypeSelectionViewModel @Inject constructor(
    private val getArchetypeInfoListUseCase: GetArchetypeInfoListUseCase,
    private val userRepository: UserRepository,
    getBuildMotionsUseCase: GetBuildMotionsUseCase,
    getMyStickmanUseCase: GetMyStickmanUseCase
) : ViewModel() {

    data class UiState(
        val archetypes: List<ArchetypeInfo> = emptyList(),
        /** The picked chip. [motions] follow a moment later: the file of a press is read when it's needed for the first time. */
        val lift: LiftType = LiftType.SQUAT,
        /** "Me" is missing without a height. */
        val motions: Map<Archetype, BodyMotion> = emptyMap(),
        /** Null while loading. */
        val selectedArchetype: Archetype? = null,
        val isLoading: Boolean = true,
        val showDisclaimer: Boolean = false,
        /** No height saved yet, so "Me" can't be drawn. */
        val needsBodyProfile: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val lift = MutableStateFlow(LiftType.SQUAT)

    init {
        viewModelScope.launch {
            val infos = getArchetypeInfoListUseCase.execute()
            lift.flatMapLatest { lift ->
                combine(
                    getBuildMotionsUseCase.execute(Archetype.FIXED + Archetype.CUSTOM, lift),
                    getMyStickmanUseCase.execute(lift),
                    userRepository.getSelectedArchetype()
                ) { builds, me, picked ->
                    UiState(
                        archetypes = infos, motions = if (me == null) builds else builds + (Archetype.ME to me.motion),
                        selectedArchetype = shownBuild(picked, hasBodyProfile = me != null), isLoading = false, needsBodyProfile = me == null
                    )
                }
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { state ->
                    _uiState.update { state.copy(lift = it.lift, showDisclaimer = it.showDisclaimer) }
                    prepare(state.motions.values)
                }
        }
        viewModelScope.launch {
            val alreadyShown = userRepository.getBiomechanicsDisclaimerShown().first()
            if (!alreadyShown) _uiState.update { it.copy(showDisclaimer = true) }
        }
    }

    fun onLiftSelected(chosen: LiftType) {
        lift.value = chosen
        _uiState.update { it.copy(lift = chosen) }
    }

    /** Six men at once: their pictures are worked out before each one is needed. */
    private suspend fun prepare(motions: Collection<BodyMotion>) = withContext(Dispatchers.Default) {
        motions.mapNotNull { it.press }.forEach { man ->
            ensureActive()
            man.prepare()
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

/** What the user [picked]; without a pick "Me" as soon as there are measurements. */
internal fun shownBuild(picked: Archetype?, hasBodyProfile: Boolean): Archetype = when {
    picked != null && (picked != Archetype.ME || hasBodyProfile) -> picked
    hasBodyProfile -> Archetype.ME
    else -> Archetype.PROPORTIONAL
}
