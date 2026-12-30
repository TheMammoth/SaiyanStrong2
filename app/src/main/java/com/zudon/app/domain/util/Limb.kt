package com.zudon.app.domain.util

import com.zudon.app.domain.model.LimbRatios
import kotlin.math.roundToInt

/**
 * The eight lengths of a man in Body mechanics, as shares of the height. [range] = both ends of the slider, [balanced] = the
 * balanced man, [shown] = what the number next to the slider is multiplied with (a width is saved as a half).
 */
enum class Limb(val label: String, val range: ClosedFloatingPointRange<Float>, val balanced: Float, private val shown: Float = 1f) {
    THIGH("Thigh", 0.17f..0.30f, 0.23f),
    SHIN("Shin", 0.19f..0.33f, 0.27f),
    BACK("Back", 0.22f..0.35f, 0.29f),
    UPPER_ARM("Upper arm", 0.15f..0.225f, 0.186f),
    FOREARM("Forearm", 0.115f..0.18f, 0.146f),
    SHOULDER_WIDTH("Shoulder width", 0.07f..0.115f, 0.09f, shown = 2f),
    HIP_WIDTH("Hip width", 0.05f..0.105f, 0.07f, shown = 2f),
    /** The drawing only has the part from the ankle to the ball of the foot. */
    FOOT("Foot length", 0.07f..0.14f, 0.10f, shown = 1.45f);

    fun of(ratios: LimbRatios): Float = when (this) {
        THIGH -> ratios.thighRatio
        SHIN -> ratios.shankRatio
        BACK -> ratios.torsoRatio
        UPPER_ARM -> ratios.upperArmRatio
        FOREARM -> ratios.forearmRatio
        SHOULDER_WIDTH -> ratios.shoulderHalfRatio
        HIP_WIDTH -> ratios.hipHalfRatio
        FOOT -> ratios.footLenRatio
    }

    /** [ratios] with this one at [value], or at the nearest end of the slider. */
    fun put(ratios: LimbRatios, value: Float): LimbRatios {
        val share = value.coerceIn(range)
        return when (this) {
            THIGH -> ratios.copy(thighRatio = share)
            SHIN -> ratios.copy(shankRatio = share)
            BACK -> ratios.copy(torsoRatio = share)
            UPPER_ARM -> ratios.copy(upperArmRatio = share)
            FOREARM -> ratios.copy(forearmRatio = share)
            SHOULDER_WIDTH -> ratios.copy(shoulderHalfRatio = share)
            HIP_WIDTH -> ratios.copy(hipHalfRatio = share)
            FOOT -> ratios.copy(footLenRatio = share)
        }
    }

    fun shownCm(ratios: LimbRatios, heightCm: Double): Int = (of(ratios) * heightCm * shown).roundToInt()

    /** How long a part of [share] of the height is next to the balanced man's, never outside the slider: only for a drawing. */
    fun drawn(share: Double): Double = share.coerceIn(range.start.toDouble(), range.endInclusive.toDouble()) / balanced
}

/** The eight lengths in the order of [Limb], to keep them while a page is closed. */
fun LimbRatios.lengthShares(): FloatArray = Limb.entries.map { it.of(this) }.toFloatArray()

fun LimbRatios.withLengthShares(shares: FloatArray): LimbRatios =
    Limb.entries.zip(shares.toList()).fold(this) { ratios, (limb, share) -> limb.put(ratios, share) }

/** Lengths from an older version may be outside the sliders: they go to the nearest end. */
fun LimbRatios.inSliderRange(): LimbRatios = Limb.entries.fold(this) { ratios, limb -> limb.put(ratios, limb.of(ratios)) }
