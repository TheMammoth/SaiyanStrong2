package com.zudon.app.presentation.screens.biomechanics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.GetBuildMotionsUseCase
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.BuildLengths
import com.zudon.app.domain.util.buildMotion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [UserRepository] called directly for the ratio get/set — same simple-pass-through precedent
 * as [ArchetypeSelectionViewModel]'s selected-archetype/disclaimer calls. */
@HiltViewModel
class CustomProportionsViewModel @Inject constructor(
    private val getBuildMotionsUseCase: GetBuildMotionsUseCase,
    private val userRepository: UserRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    data class UiState(
        val ratios: LimbRatios = DEFAULT_RATIOS,
        /** What he does: the squat or the deadlift. Always the lift of [motion]. */
        val lift: LiftType = LiftType.SQUAT,
        /** The [lift] with these ratios. */
        val motion: BodyMotion? = null,
        /** The names under the slider, the same as on the page of a lift. */
        val phaseTicks: List<BiomechanicsVisualizerViewModel.PhaseTick> = emptyList(),
        val isLoading: Boolean = true,
        val justSaved: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState(lift = LiftType.valueOf(savedStateHandle[LIFT] ?: LiftType.SQUAT.name)))
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var heightCm = BuildLengths.DEFAULT_HEIGHT_CM

    init {
        viewModelScope.launch {
            heightCm = getBuildMotionsUseCase.height().first()
            show(userRepository.getCustomLimbRatios().first())
        }
    }

    private fun show(ratios: LimbRatios) {
        draw(ratios, _uiState.value.lift)
        _uiState.update { it.copy(isLoading = false, justSaved = false) }
    }

    private fun draw(ratios: LimbRatios, lift: LiftType) {
        val motion = buildMotion(BuildLengths.custom(ratios, heightCm), lift)
        _uiState.update { it.copy(ratios = ratios, lift = lift, motion = motion, phaseTicks = motion.phaseTicks()) }
    }

    /** Only another picture: the ratios stay, saved or not. */
    fun onLiftSelected(lift: LiftType) {
        savedStateHandle[LIFT] = lift.name
        if (_uiState.value.isLoading) _uiState.update { it.copy(lift = lift) } else draw(_uiState.value.ratios, lift)
    }

    fun onThighRatioChanged(value: Float) = updateRatios { it.copy(thighRatio = value) }
    fun onShankRatioChanged(value: Float) = updateRatios { it.copy(shankRatio = value) }
    fun onTorsoRatioChanged(value: Float) = updateRatios { it.copy(torsoRatio = value) }
    fun onShoulderHalfRatioChanged(value: Float) = updateRatios { it.copy(shoulderHalfRatio = value) }
    fun onHipHalfRatioChanged(value: Float) = updateRatios { it.copy(hipHalfRatio = value) }
    fun onFootLenRatioChanged(value: Float) = updateRatios { it.copy(footLenRatio = value) }

    private inline fun updateRatios(transform: (LimbRatios) -> LimbRatios) {
        show(transform(_uiState.value.ratios))
    }

    fun onSave() {
        viewModelScope.launch {
            userRepository.setCustomLimbRatios(_uiState.value.ratios)
            _uiState.update { it.copy(justSaved = true) }
        }
    }

    companion object {
        private const val LIFT = "lift"
        val DEFAULT_RATIOS = LimbRatios(
            thighRatio = 0.230f, shankRatio = 0.270f, torsoRatio = 0.29f, headNeckRatio = 0.16f,
            footLenRatio = 0.10f, shoulderHalfRatio = 0.090f, hipHalfRatio = 0.070f,
            kneeHalfRatio = 0.050f, ankleHalfRatio = 0.045f, barRiseRatio = 0.04f, gripHalfRatio = 0.12f
        )
    }
}
