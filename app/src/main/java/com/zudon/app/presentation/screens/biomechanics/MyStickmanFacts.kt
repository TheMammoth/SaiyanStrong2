package com.zudon.app.presentation.screens.biomechanics

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.DeadliftStance
import com.zudon.app.domain.model.ExerciseRom
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.usecase.MyStickman
import com.zudon.app.domain.util.BodyStickmanBuilder
import com.zudon.app.domain.util.isDrawnFromTheSide
import com.zudon.app.presentation.screens.body.formatCm
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MODEL_FACT = "This is a model made from your lengths. Your real angles can differ."

/** The lines under the "Me" drawing: distances, angles, and what is only an estimate. */
internal fun myStickmanFacts(me: MyStickman, lift: LiftType): List<String> =
    if (lift.isDrawnFromTheSide) sideFacts(me, lift) else myTurnedFacts(me, lift)

/**
 * What the page of a press says to everybody. [typeFacts] come first; they already say where the bar goes, so that line is only
 * there without them. [type] = whose page it is: long and short arms get a line of their own.
 */
internal fun turnedFacts(lift: LiftType, typeFacts: List<String> = emptyList(), type: Archetype? = null): List<String> = typeFacts + listOfNotNull(
    when (type) {
        Archetype.LONG_FEMUR -> "The arms are long here, so the bar has a longer way."
        Archetype.SHORT_FEMUR -> "The arms are short here, so the bar has a shorter way."
        else -> null
    },
    "The red curve is the way of the bar. The dotted line is straight up, to compare.",
    if (typeFacts.isNotEmpty()) null
    else if (lift == LiftType.BENCH) "The bar goes from the lower chest back over the shoulders, so it also moves towards your head."
    else "The bar goes around the face and ends over the middle of the feet."
)

private fun myTurnedFacts(me: MyStickman, lift: LiftType): List<String> = buildList {
    if (lift == LiftType.BENCH) me.rom?.let { rom ->
        rom.distanceText()?.let { (distance, source) -> add("The app uses $distance for your bench press ($source).") }
    }
    addAll(turnedFacts(lift))
    if (lift == LiftType.BENCH) {
        add("Your arch isn't drawn." + if (me.style?.gripWidthCm == null) " The grip width is an estimate." else "")
    }
    addEstimated(me)
    add(MODEL_FACT)
}

/** "≈ 32 cm" and where it's from; null without a height. */
private fun ExerciseRom.distanceText(): Pair<String, String>? = result?.let {
    "${if (it.estimated) "≈ " else ""}${formatCm(it.romCm)} cm" to if (fromNormal) "the lift's normal number" else it.source.label.lowercase()
}

private fun MutableList<String>.addEstimated(me: MyStickman) {
    if (me.body.estimated.isNotEmpty()) {
        add("≈ Estimated from your height: ${me.body.estimated.joinToString(", ")}. Check these in Body measurements.")
    }
}

private fun sideFacts(me: MyStickman, lift: LiftType): List<String> = buildList {
    val body = me.body
    val result = me.rom?.result
    val drawn = me.motion.barTravelCm
    if (drawn != null && result != null) {
        val app = me.rom.distanceText()?.let { (distance, source) -> "$distance ($source)" }
        if (abs(drawn - result.romCm) <= BodyStickmanBuilder.MATCH_CM) {
            add("The bar moves ${drawn.roundToInt()} cm here. The app uses $app.")
        } else {
            add(
                "The bar moves ${drawn.roundToInt()} cm here, but the app uses $app. " + when {
                    lift == LiftType.DEADLIFT -> "The drawing goes from a 45 cm plate to your knuckle height, pulled conventionally."
                    body.kneeTravelCm != null -> "It's drawn from your knee travel. One of your measurements may be off."
                    else -> "No realistic shin angle fits that number. One of your measurements may be off."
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
    add("Your thighs are ${"%.0f".format(100 * body.thighCm / body.heightCm)}% of your height. About 25% is average.")
    if (lift == LiftType.SQUAT && body.squatHipCm == null) {
        add("Your squat depth isn't measured, so it stops with your thighs level.")
    }
    if (me.style?.stance == DeadliftStance.SUMO) add("Sumo needs a view from the front, so this shows a conventional pull.")
    addEstimated(me)
    add(MODEL_FACT)
}
