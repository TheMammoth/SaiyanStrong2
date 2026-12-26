package com.saiyanstrong.presentation.screens.biomechanics

import com.saiyanstrong.domain.model.BiomechanicsPhase
import com.saiyanstrong.domain.model.StickmanKeyframe
import com.saiyanstrong.presentation.screens.biomechanics.BiomechanicsVisualizerViewModel.PhaseTick

/** The names under the slider, each where the stickman is in that pose. The slider goes through [keyframes] in equal steps. */
internal fun phaseTicks(keyframes: List<StickmanKeyframe>): List<PhaseTick> {
    if (keyframes.size < 2) return emptyList()
    return keyframes.mapIndexedNotNull { index, keyframe ->
        phaseLabel(keyframe.phase)?.let { PhaseTick(fraction = index.toFloat() / keyframes.lastIndex, label = it) }
    }
}

/** Short label per phase; unlabelled phases produce no tick (keeps the track uncrowded). */
private fun phaseLabel(phase: BiomechanicsPhase): String? = when (phase) {
    BiomechanicsPhase.STANDING -> "STAND"
    BiomechanicsPhase.PARALLEL -> "PARALLEL"
    BiomechanicsPhase.BOTTOM -> "BOTTOM"
    BiomechanicsPhase.ASCENT_STICK -> "GRIND"
    BiomechanicsPhase.SETUP -> "FLOOR"
    BiomechanicsPhase.KNEE_PASS -> "KNEES"
    BiomechanicsPhase.LOCKOUT -> "LOCK"
    BiomechanicsPhase.PRESS_RACK -> "RACK"
    BiomechanicsPhase.PRESS_STICK -> "STICK"
    BiomechanicsPhase.PRESS_LOCKOUT -> "LOCK"
    BiomechanicsPhase.BENCH_TOP -> "LOCK"
    BiomechanicsPhase.BENCH_CHEST -> "CHEST"
    else -> null
}
