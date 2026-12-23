package com.saiyanstrong.presentation.screens.biomechanics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.model.LimbRatios
import com.saiyanstrong.domain.model.NodePosition
import com.saiyanstrong.domain.model.StickmanKeyframe
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.usecase.GetArchetypeAnimationUseCase
import com.saiyanstrong.domain.usecase.GetLiftLoadUseCase
import com.saiyanstrong.domain.usecase.GetMyStickmanUseCase
import com.saiyanstrong.domain.usecase.LiftLoad
import com.saiyanstrong.domain.usecase.MyStickman
import com.saiyanstrong.domain.util.JointDemandCalculator
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import com.saiyanstrong.domain.util.StickmanInterpolator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Until a set is logged. */
private const val DEFAULT_LOAD_KG = 100.0
private const val MAX_LOAD_KG = 600.0

@HiltViewModel
class BiomechanicsVisualizerViewModel @Inject constructor(
    private val getArchetypeAnimationUseCase: GetArchetypeAnimationUseCase,
    private val getMyStickmanUseCase: GetMyStickmanUseCase,
    private val getLiftLoadUseCase: GetLiftLoadUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** A labelled marker under the rep-timeline slider. [fraction] is 0..1 along the track. */
    data class PhaseTick(val fraction: Float, val label: String)

    data class UiState(
        val nodes: List<NodePosition> = emptyList(),
        val archetypeName: String = "",
        val liftName: String = "",
        val mechanicalFacts: List<String> = emptyList(),
        val stanceCue: String = "",
        val irrelevantCue: String = "",
        val isLoading: Boolean = true,
        val sliderProgress: Float = 0f,
        val phaseTicks: List<PhaseTick> = emptyList(),
        /** "Me" only: the lift's styles, and the one drawn (null = the usual way). */
        val styles: List<LiftStyle> = emptyList(),
        val styleId: Long? = null,
        /** The style next to it, when two are compared, and both names. */
        val compareNodes: List<NodePosition> = emptyList(),
        val names: List<String> = emptyList(),
        val demand: DemandUi? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val archetype = Archetype.valueOf(checkNotNull(savedStateHandle.get<String>("archetype")))
    private val lift = LiftType.valueOf(checkNotNull(savedStateHandle.get<String>("lift")))
    private var keyframes = emptyList<StickmanKeyframe>()
    private var ratios: LimbRatios? = null
    private val styleId = MutableStateFlow<Long?>(null)
    private val compareId = MutableStateFlow<Long?>(null)
    private val loadOverrideKg = MutableStateFlow<Double?>(null)

    init {
        if (archetype == Archetype.ME) collectMe() else loadArchetype()
    }

    /** Everything the "Me" view is calculated from. */
    private class MeData(val me: MyStickman, val other: MyStickman?, val load: LiftLoad, val loadOverrideKg: Double?) {
        val loadKg: Double get() = loadOverrideKg ?: load.lastSetKg ?: DEFAULT_LOAD_KG
    }

    private var meData: MeData? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun collectMe() {
        viewModelScope.launch {
            combine(
                styleId.flatMapLatest { getMyStickmanUseCase.execute(lift, it) },
                compareId.flatMapLatest { id ->
                    if (id == null) flowOf(null) else getMyStickmanUseCase.execute(lift, id.takeIf { it != LiftStyle.NONE_ID })
                },
                styleId.flatMapLatest { getLiftLoadUseCase.execute(lift, it) },
                loadOverrideKg
            ) { me, other, load, override -> me?.let { MeData(it, other, load, override) } }
                .map { data -> data?.let { it to demandUi(it) } }
                .flowOn(Dispatchers.Default)
                .collect { result ->
                    val (data, demand) = result ?: return@collect
                    val me = data.me
                    meData = data
                    _uiState.update {
                        it.copy(
                            archetypeName = archetype.displayName(), liftName = lift.displayName(),
                            mechanicalFacts = myStickmanFacts(me, lift), styles = me.styles, styleId = me.style?.id,
                            phaseTicks = me.motion.ticks.map { t -> PhaseTick(t.fraction, t.label) },
                            names = listOfNotNull(me, data.other).map { m -> m.styleName() },
                            demand = demand, isLoading = false
                        )
                    }
                    onSliderChanged(_uiState.value.sliderProgress)
                }
        }
    }

    private fun demandUi(data: MeData): DemandUi? {
        val me = data.me
        if (!me.hasDemand()) return null
        val bodyweightKg = data.load.bodyweightKg ?: return DemandUi(data.loadKg, shares = null)
        val shares = listOfNotNull(me, data.other).map { demandShare(it, data.loadKg, bodyweightKg) }
        val options = if (lift != LiftType.SQUAT) emptyList() else {
            (listOf(LiftStyle.NONE_ID to "No style") + me.styles.map { it.id to it.name })
                .filter { it.first != (me.style?.id ?: LiftStyle.NONE_ID) }
        }
        return DemandUi(
            data.loadKg, shares, notes = demandNotes(me, data.other, shares, lift),
            compareOptions = options, compareId = compareId.value
        )
    }

    fun onStyleSelected(id: Long?) {
        if (compareId.value == (id ?: LiftStyle.NONE_ID)) compareId.value = null
        styleId.value = id
    }

    fun onCompareSelected(id: Long?) { compareId.value = id }

    fun onLoadStep(stepKg: Double) {
        val current = meData?.loadKg ?: return
        loadOverrideKg.value = (current + stepKg).coerceIn(0.0, MAX_LOAD_KG)
    }

    private fun loadArchetype() {
        viewModelScope.launch {
            val animation = getArchetypeAnimationUseCase.execute(archetype, lift)
            keyframes = animation.keyframes
            ratios = animation.limbRatios
            _uiState.update {
                it.copy(
                    archetypeName = archetype.displayName(),
                    liftName = lift.displayName(),
                    mechanicalFacts = animation.mechanicalFacts,
                    stanceCue = animation.stanceCue,
                    irrelevantCue = animation.irrelevantCue,
                    phaseTicks = buildPhaseTicks(animation.keyframes),
                    isLoading = false
                )
            }
            onSliderChanged(0f)
        }
    }

    fun onSliderChanged(progress: Float) {
        meData?.let { data ->
            val now = data.load.bodyweightKg?.let { bodyweightKg ->
                data.me.motion.sideAt?.let { JointDemandCalculator.at(it(progress), data.loadKg, bodyweightKg) }
            }
            _uiState.update {
                it.copy(
                    nodes = data.me.motion.nodesAt(progress), compareNodes = data.other?.motion?.nodesAt(progress).orEmpty(),
                    sliderProgress = progress, demand = it.demand?.copy(now = now)
                )
            }
            return
        }
        val currentRatios = ratios ?: return
        val nodes = StickmanInterpolator.interpolate(keyframes, currentRatios, progress, lift)
        _uiState.update { it.copy(nodes = nodes, sliderProgress = progress) }
    }

    private fun buildPhaseTicks(keyframes: List<StickmanKeyframe>): List<PhaseTick> {
        if (keyframes.size < 2) return emptyList()
        val lastIndex = keyframes.size - 1
        return keyframes.mapIndexedNotNull { index, keyframe ->
            phaseLabel(keyframe.phase)?.let {
                PhaseTick(fraction = index.toFloat() / lastIndex, label = it)
            }
        }
    }

    /** Short label per phase; unlabelled phases produce no tick (keeps the track uncrowded). */
    private fun phaseLabel(phase: com.saiyanstrong.domain.model.BiomechanicsPhase): String? = when (phase) {
        com.saiyanstrong.domain.model.BiomechanicsPhase.STANDING -> "STAND"
        com.saiyanstrong.domain.model.BiomechanicsPhase.PARALLEL -> "PARALLEL"
        com.saiyanstrong.domain.model.BiomechanicsPhase.BOTTOM -> "BOTTOM"
        com.saiyanstrong.domain.model.BiomechanicsPhase.ASCENT_STICK -> "GRIND"
        com.saiyanstrong.domain.model.BiomechanicsPhase.SETUP -> "FLOOR"
        com.saiyanstrong.domain.model.BiomechanicsPhase.KNEE_PASS -> "KNEES"
        com.saiyanstrong.domain.model.BiomechanicsPhase.LOCKOUT -> "LOCK"
        com.saiyanstrong.domain.model.BiomechanicsPhase.PRESS_RACK -> "RACK"
        com.saiyanstrong.domain.model.BiomechanicsPhase.PRESS_STICK -> "STICK"
        com.saiyanstrong.domain.model.BiomechanicsPhase.PRESS_LOCKOUT -> "LOCK"
        com.saiyanstrong.domain.model.BiomechanicsPhase.BENCH_TOP -> "LOCK"
        com.saiyanstrong.domain.model.BiomechanicsPhase.BENCH_CHEST -> "CHEST"
        else -> null
    }
}

/** Placeholder display strings — Archetype/LiftType stay plain enums (JSON-serializable,
 * no UI concerns baked in); [com.saiyanstrong.domain.model.ArchetypeInfo.name] is the real
 * source of truth for archetype display names elsewhere (card labels), but the visualizer's
 * SavedStateHandle only carries the enum, so this small mapping covers the title bar. */
fun Archetype.displayName(): String = when (this) {
    Archetype.LONG_FEMUR -> "Long Femur"
    Archetype.SHORT_FEMUR -> "Short Femur"
    Archetype.PROPORTIONAL -> "Proportional"
    Archetype.WIDE_HIP -> "Wide Hip"
    Archetype.CUSTOM -> "Custom"
    Archetype.ME -> "Me"
}

fun LiftType.displayName(): String = when (this) {
    LiftType.SQUAT -> "Squat"
    LiftType.DEADLIFT -> "Deadlift"
    LiftType.OVERHEAD_PRESS -> "Overhead Press"
    LiftType.BENCH -> "Bench Press"
}
