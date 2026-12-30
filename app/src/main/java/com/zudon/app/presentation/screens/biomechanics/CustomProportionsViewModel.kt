package com.zudon.app.presentation.screens.biomechanics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.GetBuildMotionsUseCase
import com.zudon.app.domain.usecase.GetMyStickmanUseCase
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.BuildLengths
import com.zudon.app.domain.util.Limb
import com.zudon.app.domain.util.lengthShares
import com.zudon.app.domain.util.withLengthShares
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [UserRepository] called directly for the ratio get/set — same simple-pass-through precedent
 * as [ArchetypeSelectionViewModel]'s selected-archetype/disclaimer calls. */
@HiltViewModel
class CustomProportionsViewModel @Inject constructor(
    private val getBuildMotionsUseCase: GetBuildMotionsUseCase,
    private val getMyStickmanUseCase: GetMyStickmanUseCase,
    private val userRepository: UserRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    data class UiState(
        /** Where the sliders are. The man follows a moment later. */
        val ratios: LimbRatios = DEFAULT_RATIOS,
        val lift: LiftType = LiftType.SQUAT,
        /** Null until he was calculated for the first time. */
        val motion: BodyMotion? = null,
        /** The names under the slider, the same as on the page of a lift. */
        val phaseTicks: List<BiomechanicsVisualizerViewModel.PhaseTick> = emptyList(),
        val heightCm: Double = BuildLengths.DEFAULT_HEIGHT_CM,
        val isLoading: Boolean = true,
        /** He started as another man, and there are own lengths that would be lost. */
        val replacesSaved: Boolean = false,
        val justSaved: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState(lift = LiftType.valueOf(savedStateHandle[LIFT] ?: LiftType.SQUAT.name)))
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val heightCm = getBuildMotionsUseCase.height().first()
            val saved = userRepository.getCustomLimbRatios().first()
            val from = savedStateHandle.get<String>(FROM)?.let(Archetype::valueOf)
            val kept = savedStateHandle.get<FloatArray>(LENGTHS)
            val start = if (kept != null) saved.withLengthShares(kept) else lengthsOf(from, saved, heightCm)
            _uiState.update {
                it.copy(ratios = start, heightCm = heightCm, isLoading = false, replacesSaved = from != null && saved != DEFAULT_RATIOS)
            }
            // While he is calculated the finger moves on: the state only keeps the newest place, so nothing piles up.
            _uiState.map { it.ratios to it.lift }.distinctUntilChanged().collect { (ratios, lift) ->
                val motion = getBuildMotionsUseCase.custom(ratios, lift, heightCm)
                _uiState.update { it.copy(motion = motion, phaseTicks = motion.phaseTicks()) }
            }
        }
    }

    /** The sliders for the man [from] whose page this was opened; the [saved] ones without him. */
    private suspend fun lengthsOf(from: Archetype?, saved: LimbRatios, heightCm: Double): LimbRatios {
        val body = when (from) {
            null, Archetype.CUSTOM -> null
            Archetype.ME -> getMyStickmanUseCase.execute(_uiState.value.lift).flowOn(Dispatchers.Default).first()?.body
            else -> BuildLengths.of(from, heightCm, saved)
        }
        return if (body == null) saved else BuildLengths.ratiosOf(body, saved)
    }

    /** Only another picture: the lengths stay, saved or not. */
    fun onLiftSelected(lift: LiftType) {
        savedStateHandle[LIFT] = lift.name
        _uiState.update { it.copy(lift = lift) }
    }

    fun onLengthChanged(limb: Limb, share: Float) = changeTo(limb.put(_uiState.value.ratios, share))

    fun onBackToBalanced() = changeTo(DEFAULT_RATIOS)

    private fun changeTo(ratios: LimbRatios) {
        if (_uiState.value.isLoading) return
        savedStateHandle[LENGTHS] = ratios.lengthShares()
        _uiState.update { it.copy(ratios = ratios, justSaved = false) }
    }

    fun onSave() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            userRepository.setCustomLimbRatios(_uiState.value.ratios)
            _uiState.update { it.copy(justSaved = true) }
        }
    }

    companion object {
        private const val LIFT = "lift"
        private const val FROM = "from"
        private const val LENGTHS = "lengths"
        /** The balanced man, also what the repository gives as long as nothing is saved. */
        val DEFAULT_RATIOS = LimbRatios(
            thighRatio = 0.230f, shankRatio = 0.270f, torsoRatio = 0.29f, headNeckRatio = 0.16f,
            footLenRatio = 0.10f, shoulderHalfRatio = 0.090f, hipHalfRatio = 0.070f,
            kneeHalfRatio = 0.050f, ankleHalfRatio = 0.045f, barRiseRatio = 0.04f, gripHalfRatio = 0.12f
        )
    }
}
