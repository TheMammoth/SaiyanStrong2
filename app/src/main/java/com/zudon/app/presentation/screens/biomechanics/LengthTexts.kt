package com.zudon.app.presentation.screens.biomechanics

import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.util.Limb

/** What a longer or wider part does in this lift, for the line under its slider. What matters most comes first (`DOES` in docs/bendable_man/preview.html). */
internal fun lengthTexts(lift: LiftType): List<Pair<Limb, String>> = when (lift) {
    LiftType.SQUAT -> listOf(
        Limb.THIGH to "Longer: you lean further forward",
        Limb.BACK to "Longer: you stay more upright",
        Limb.SHIN to "Longer: the knees go further forward, you stay more upright",
        Limb.HIP_WIDTH to "Wider: a wider stance, knees out, more upright",
        Limb.FOOT to "Longer: the bar sits further forward, a little more lean",
        Limb.FOREARM to "Only your arms on the bar",
        Limb.UPPER_ARM to "Hardly changes the squat",
        Limb.SHOULDER_WIDTH to "Hardly changes the squat"
    )
    LiftType.DEADLIFT -> listOf(
        Limb.BACK to "Longer: more upright, the hips start lower",
        Limb.THIGH to "Longer: more lean, the hips start higher and further back",
        Limb.UPPER_ARM to "Longer: the hips start higher, a shorter way",
        Limb.FOREARM to "Longer: the hips start higher, a shorter way",
        Limb.SHIN to "Longer: a longer way for the bar",
        Limb.HIP_WIDTH to "Wider: a wider grip, a slightly longer way",
        Limb.SHOULDER_WIDTH to "Hardly changes the deadlift",
        Limb.FOOT to "Hardly changes the deadlift"
    )
    LiftType.OVERHEAD_PRESS -> listOf(
        Limb.UPPER_ARM to "Longer: elbows further forward at the start, a longer way",
        Limb.FOREARM to "Longer: elbows further behind the bar at the start, a longer way",
        Limb.SHOULDER_WIDTH to "Wider: a wider grip",
        Limb.BACK to "Only how tall he stands",
        Limb.THIGH to "Only how tall he stands",
        Limb.SHIN to "Only how tall he stands",
        Limb.HIP_WIDTH to "Only a wider stand",
        Limb.FOOT to "Hardly changes the press"
    )
    LiftType.BENCH -> listOf(
        Limb.FOREARM to "Longer: elbows lower at the chest, a longer way",
        Limb.UPPER_ARM to "Longer: a wider grip (up to 81 cm), a longer way",
        Limb.SHOULDER_WIDTH to "Wider: a wider grip (up to 81 cm)",
        Limb.SHIN to "How high the knees are and where the feet stand",
        Limb.THIGH to "Where the feet stand",
        Limb.BACK to "Where the hips lie on the bench",
        Limb.HIP_WIDTH to "Only a wider stand",
        Limb.FOOT to "Hardly changes the bench press"
    )
}
