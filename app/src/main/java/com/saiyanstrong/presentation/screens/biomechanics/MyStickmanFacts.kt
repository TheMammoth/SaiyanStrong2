package com.saiyanstrong.presentation.screens.biomechanics

import com.saiyanstrong.domain.model.DeadliftStance
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.usecase.MyStickman
import com.saiyanstrong.domain.util.BodyStickmanBuilder
import com.saiyanstrong.presentation.screens.body.formatCm
import kotlin.math.abs
import kotlin.math.roundToInt

/** The lines under the "Me" stickman: distances, angles, and what is only an estimate. */
internal fun myStickmanFacts(me: MyStickman, lift: LiftType): List<String> = buildList {
    val body = me.body
    val result = me.rom?.result
    val drawn = me.motion.barTravelCm
    if (drawn != null && result != null) {
        val source = if (me.rom.fromNormal) "the lift's normal number" else result.source.label.lowercase()
        val app = "${if (result.estimated) "≈ " else ""}${formatCm(result.romCm)} cm ($source)"
        if (abs(drawn - result.romCm) <= BodyStickmanBuilder.MATCH_CM) {
            add("The bar moves ${drawn.roundToInt()} cm here. The app uses $app.")
        } else {
            add(
                "The bar moves ${drawn.roundToInt()} cm here, but the app uses $app. " + when {
                    lift == LiftType.DEADLIFT -> "The drawing goes from a 45 cm plate to your knuckle height, pulled conventionally."
                    lift == LiftType.SQUAT && body.kneeTravelCm != null -> "It's drawn from your knee travel. One of your measurements may be off."
                    lift == LiftType.SQUAT -> "No realistic shin angle fits that number. One of your measurements may be off."
                    else -> "One of your measurements may be off."
                }
            )
        }
    }
    if (lift == LiftType.SQUAT) me.adjustedKneeTravelCm?.let { drawn ->
        add(
            "With your lengths, the bar can't stay over mid-foot at ${formatCm(body.kneeTravelCm ?: drawn)} cm of knee travel, " +
                "so it's drawn with ${drawn.roundToInt()} cm. One of your measurements may be off."
        )
    }
    val shin = me.motion.shinLeanDeg?.roundToInt()
    val torso = me.motion.torsoLeanDeg?.roundToInt()
    if (shin != null && torso != null) {
        add((if (lift == LiftType.SQUAT) "At the bottom" else "At the start") + ", your shins lean $shin° forward and your torso $torso°.")
    }
    if (lift == LiftType.SQUAT || lift == LiftType.DEADLIFT) {
        add("Your thighs are ${"%.0f".format(100 * body.thighCm / body.heightCm)}% of your height. About 25% is average.")
    }
    if (lift == LiftType.SQUAT && body.squatHipCm == null) {
        add("Your squat depth isn't measured, so it stops with your thighs level.")
    }
    if (me.style?.stance == DeadliftStance.SUMO) add("Sumo needs a view from the front, so this shows a conventional pull.")
    if (lift == LiftType.BENCH) add("Your arch and grip width aren't drawn, only how far the bar moves.")
    if (body.estimated.isNotEmpty()) {
        add("≈ Estimated from your height: ${body.estimated.joinToString(", ")}. Check these in Body measurements.")
    }
    add("This is a model made from your lengths. Your real angles can differ.")
}
