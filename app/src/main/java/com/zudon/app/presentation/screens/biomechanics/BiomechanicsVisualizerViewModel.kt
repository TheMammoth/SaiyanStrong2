package com.zudon.app.presentation.screens.biomechanics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.model.NodePosition
import com.zudon.app.domain.model.StickmanKeyframe
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.usecase.GetArchetypeAnimationUseCase
import com.zudon.app.domain.usecase.GetLiftLoadUseCase
import com.zudon.app.domain.usecase.GetBuildMotionsUseCase
import com.zudon.app.domain.usecase.GetMyStickmanUseCase
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.RepTiming
import com.zudon.app.domain.util.isDrawnFromTheSide
import com.zudon.app.domain.usecase.LiftLoad
import com.zudon.app.domain.usecase.MyStickman
import com.zudon.app.domain.util.JointDemandCalculator
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import com.zudon.app.domain.util.StickmanInterpolator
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
    private val getBuildMotionsUseCase: GetBuildMotionsUseCase,
    private val getMyStickmanUseCase: GetMyStickmanUseCase,
    private val getLiftLoadUseCase: GetLiftLoadUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** A labelled marker under the rep-timeline slider. [fraction] is 0..1 along the track. */
    data class PhaseTick(val fraction: Float, val label: String)

    data class UiState(
        /** Squat and deadlift are drawn as the man, the others as the stick figure. */
        val hasMan: Boolean = false,
        /** The man, and the one next to him when two styles are compared. The page moves them itself. */
        val motion: BodyMotion? = null,
        val compareMotion: BodyMotion? = null,
        /** "Me" squats without a measured depth or knee travel. */
        val isAssumed: Boolean = false,
        /** Where he stands when nothing may move. */
        val stillProgress: Float = 0f,
        /** The stick figure at [sliderProgress]. */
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
        /** Both names, when two are compared. */
        val names: List<String> = emptyList(),
        val demand: DemandUi? = null
    )

    private val archetype = Archetype.valueOf(checkNotNull(savedStateHandle.get<String>("archetype")))
    private val lift = LiftType.valueOf(checkNotNull(savedStateHandle.get<String>("lift")))

    private val _uiState = MutableStateFlow(UiState(hasMan = lift.isDrawnFromTheSide, stillProgress = RepTiming.stillProgress(lift)))
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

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
                            phaseTicks = me.motion.phaseTicks(),
                            motion = me.motion, compareMotion = data.other?.motion,
                            isAssumed = lift == LiftType.SQUAT && (me.body.squatHipCm == null || me.body.kneeTravelCm == null),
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
        val sideAt = me.motion.sideAt
        return DemandUi(
            data.loadKg, shares, at = sideAt?.let { side -> { JointDemandCalculator.at(side(it), data.loadKg, bodyweightKg) } },
            notes = demandNotes(me, data.other, shares, lift),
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
                    phaseTicks = phaseTicks(animation.keyframes),
                    isLoading = false
                )
            }
            onSliderChanged(0f)
            if (lift.isDrawnFromTheSide) getBuildMotionsUseCase.execute(listOf(archetype), lift).collect { motions ->
                val motion = motions.getValue(archetype)
                _uiState.update { it.copy(motion = motion, phaseTicks = motion.phaseTicks()) }
            }
        }
    }

    /** Only for the stick figure. */
    fun onSliderChanged(progress: Float) {
        if (lift.isDrawnFromTheSide) return
        meData?.let { data ->
            _uiState.update { it.copy(nodes = data.me.motion.nodesAt(progress), sliderProgress = progress) }
            return
        }
        val currentRatios = ratios ?: return
        val nodes = StickmanInterpolator.interpolate(keyframes, currentRatios, progress, lift)
        _uiState.update { it.copy(nodes = nodes, sliderProgress = progress) }
    }
}

/** Placeholder display strings — Archetype/LiftType stay plain enums (JSON-serializable,
 * no UI concerns baked in); [com.zudon.app.domain.model.ArchetypeInfo.name] is the real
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
