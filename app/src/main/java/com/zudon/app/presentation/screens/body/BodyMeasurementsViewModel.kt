package com.zudon.app.presentation.screens.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.repository.BodyProfileRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.ArmCheck
import com.zudon.app.domain.util.BodyField
import com.zudon.app.domain.util.BodyMeasurementValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Floor-to-point instructions shown on each setup step (docs/work_metric_spec.md, section 3). */
internal fun BodyField.instruction(): String = when (this) {
    BodyField.HEIGHT -> "Stand barefoot against a wall. Measure from the floor to the top of your head."
    BodyField.BODYWEIGHT -> "Your current bodyweight. It is saved to your bodyweight log."
    BodyField.KNEE_HEIGHT -> "Stand tall. Measure from the floor to the middle of your knee joint, on the outside of the leg."
    BodyField.HIP_HEIGHT -> "Find the bony point on the side of your hip: it moves when you turn your leg in and out. Measure from the floor to it. Bone, not glute."
    BodyField.SQUAT_HIP -> "Hold the bottom of your squat at your usual depth, with a light bar or none. Have someone measure from the floor to the same bony hip point."
    BodyField.KNEE_TRAVEL -> "Hold the bottom of your squat again, seen from the side. Have someone measure how far the middle of your knee joint " +
        "is in front of your ankle bone, straight along the floor. It shows how your hips and knees share the squat."
    BodyField.KNUCKLE_HEIGHT -> "Stand tall, arms relaxed at your sides. Measure from the floor to your middle knuckle."
    BodyField.SHOULDER_HEIGHT -> "Measure from the floor to the hard bony point on top of your shoulder, at the outer edge. Bone, not muscle."
    BodyField.UPPER_ARM -> "Arm hanging. Measure from the shoulder point to the bony point on the outside of the elbow."
    BodyField.FOREARM -> "Measure from the elbow point to the crease of your wrist."
    BodyField.CALF_RANGE -> "Stand with the balls of your feet on a step. Measure floor to heel in your deepest stretch, then again " +
        "at your highest point. Enter the difference. Use your normal form."
    BodyField.FOOT_LEVER -> "Measure from the back of your heel to the big-toe joint. This estimates your calf raises."
    BodyField.CURL_RANGE -> "Hold a light weight. Measure floor to middle knuckle with your arm hanging, then again fully curled. " +
        "Enter the difference in height, not the length of the curve."
}

data class BodyMeasurementsUiState(
    val loaded: Boolean = false,
    val profile: BodyProfile? = null,
    val latestBodyweightKg: Double? = null,
    /** Null = summary page; otherwise the setup steps and where the user is. */
    val steps: List<BodyField>? = null,
    val stepIndex: Int = 0,
    val texts: Map<BodyField, String> = emptyMap(),
    val error: String? = null
) {
    val currentField: BodyField? get() = steps?.getOrNull(stepIndex)

    /** Under the field, when the last of the four numbers of the arm is in. */
    val armNote: String?
        get() {
            val field = currentField?.takeIf { it in ArmCheck.FIELDS } ?: return null
            val others = texts.filterKeys { it != field }.mapNotNull { (key, text) -> BodyMeasurementValidator.parse(text)?.let { key to it } }.toMap()
            // Not while a number is only half typed.
            if (BodyMeasurementValidator.validate(field, texts[field].orEmpty(), others) != null) return null
            val number = BodyMeasurementValidator.parse(texts[field].orEmpty()) ?: return null
            return ArmCheck.noteFor(others + (field to number))
        }
}

@HiltViewModel
class BodyMeasurementsViewModel @Inject constructor(
    private val bodyProfileRepository: BodyProfileRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BodyMeasurementsUiState())
    val uiState: StateFlow<BodyMeasurementsUiState> = _uiState.asStateFlow()

    private val latestBodyweight: StateFlow<Double?> = userRepository.getBodyWeightLogs()
        .map { logs -> logs.maxByOrNull { it.dateMs }?.weightKg }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val profile = bodyProfileRepository.getLatest().first()
            val bodyweight = userRepository.getBodyWeightLogs().first().maxByOrNull { it.dateMs }?.weightKg
            _uiState.update { it.copy(loaded = true, profile = profile, latestBodyweightKg = bodyweight) }
            if (profile == null) startSetup()
        }
        viewModelScope.launch {
            latestBodyweight.collect { kg -> _uiState.update { it.copy(latestBodyweightKg = kg) } }
        }
    }

    /** Opens the step-by-step setup, pre-filled with the last measurements. */
    fun startSetup() {
        val state = _uiState.value
        val profile = state.profile
        val texts = buildMap {
            profile?.let { p ->
                put(BodyField.HEIGHT, fmt(p.heightCm))
                p.knuckleHeightCm?.let { put(BodyField.KNUCKLE_HEIGHT, fmt(it)) }
                p.shoulderHeightCm?.let { put(BodyField.SHOULDER_HEIGHT, fmt(it)) }
                p.upperArmCm?.let { put(BodyField.UPPER_ARM, fmt(it)) }
                p.forearmCm?.let { put(BodyField.FOREARM, fmt(it)) }
                p.footLeverCm?.let { put(BodyField.FOOT_LEVER, fmt(it)) }
                p.kneeHeightCm?.let { put(BodyField.KNEE_HEIGHT, fmt(it)) }
                p.hipHeightCm?.let { put(BodyField.HIP_HEIGHT, fmt(it)) }
                p.calfRangeCm?.let { put(BodyField.CALF_RANGE, fmt(it)) }
                p.squatHipCm?.let { put(BodyField.SQUAT_HIP, fmt(it)) }
                p.kneeTravelCm?.let { put(BodyField.KNEE_TRAVEL, fmt(it)) }
                p.curlRangeCm?.let { put(BodyField.CURL_RANGE, fmt(it)) }
            }
        }
        val steps = BodyField.entries.filter {
            it != BodyField.FOOT_LEVER && it != BodyField.SQUAT_HIP && it != BodyField.KNEE_TRAVEL &&
                (it != BodyField.BODYWEIGHT || state.latestBodyweightKg == null)
        }
        _uiState.update { it.copy(steps = steps, stepIndex = 0, texts = texts, error = null) }
    }

    fun onTextChange(text: String) {
        val field = _uiState.value.currentField ?: return
        _uiState.update { it.copy(texts = it.texts + (field to text), error = null) }
    }

    fun onNext() = advance(skip = false)

    fun onSkip() = advance(skip = true)

    fun onBack() {
        val state = _uiState.value
        when {
            state.steps == null -> Unit
            state.stepIndex > 0 -> _uiState.update { it.copy(stepIndex = it.stepIndex - 1, error = null) }
            state.profile != null -> _uiState.update { it.copy(steps = null, error = null) }
        }
    }

    /** True when Back should leave the screen (summary, or the very first setup with nothing saved). */
    fun backLeavesScreen(): Boolean {
        val state = _uiState.value
        return state.steps == null || (state.stepIndex == 0 && state.profile == null)
    }

    private fun advance(skip: Boolean) {
        val state = _uiState.value
        var steps = state.steps ?: return
        val field = state.currentField ?: return
        var texts = state.texts
        if (skip) {
            if (field.required) return
            texts = texts - field
        } else {
            val error = BodyMeasurementValidator.validate(field, texts[field].orEmpty(), parsedValues(texts, except = field))
            if (error != null) {
                _uiState.update { it.copy(error = error) }
                return
            }
        }
        val isBlank = texts[field].isNullOrBlank()
        // The foot lever is only a stand-in for a skipped calf range; squat depth and knee travel need the hip height.
        if (field == BodyField.CALF_RANGE) steps = steps.withFollowUp(field, BodyField.FOOT_LEVER, show = isBlank)
        if (field == BodyField.HIP_HEIGHT) {
            steps = steps.withFollowUp(field, BodyField.KNEE_TRAVEL, show = !isBlank)
                .withFollowUp(field, BodyField.SQUAT_HIP, show = !isBlank)
        }
        if (state.stepIndex < steps.lastIndex) {
            _uiState.update { it.copy(steps = steps, texts = texts, stepIndex = it.stepIndex + 1, error = null) }
        } else {
            save(texts)
        }
    }

    private fun List<BodyField>.withFollowUp(after: BodyField, step: BodyField, show: Boolean): List<BodyField> {
        val rest = this - step
        val index = rest.indexOf(after) + 1
        return if (show) rest.take(index) + step + rest.drop(index) else rest
    }

    private fun save(texts: Map<BodyField, String>) {
        val values = parsedValues(texts, except = null)
        val height = values[BodyField.HEIGHT] ?: return
        val profile = BodyProfile(
            measuredAtMs = System.currentTimeMillis(),
            heightCm = height,
            knuckleHeightCm = values[BodyField.KNUCKLE_HEIGHT],
            shoulderHeightCm = values[BodyField.SHOULDER_HEIGHT],
            upperArmCm = values[BodyField.UPPER_ARM],
            forearmCm = values[BodyField.FOREARM],
            footLeverCm = values[BodyField.FOOT_LEVER],
            kneeHeightCm = values[BodyField.KNEE_HEIGHT],
            hipHeightCm = values[BodyField.HIP_HEIGHT],
            calfRangeCm = values[BodyField.CALF_RANGE],
            curlRangeCm = values[BodyField.CURL_RANGE],
            squatHipCm = values[BodyField.SQUAT_HIP],
            kneeTravelCm = values[BodyField.KNEE_TRAVEL]
        )
        viewModelScope.launch {
            values[BodyField.BODYWEIGHT]?.let { userRepository.logBodyWeight(it) }
            val isFirst = _uiState.value.profile == null
            bodyProfileRepository.save(profile)
            // From now on he can be drawn himself. A type picked later stays.
            if (isFirst) userRepository.setSelectedArchetype(Archetype.ME)
            _uiState.update { it.copy(profile = profile, steps = null, texts = emptyMap(), error = null) }
        }
    }

    private fun parsedValues(texts: Map<BodyField, String>, except: BodyField?): Map<BodyField, Double> =
        texts.filterKeys { it != except }.mapNotNull { (field, text) ->
            BodyMeasurementValidator.parse(text)?.let { field to it }
        }.toMap()

    private fun fmt(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)
}
