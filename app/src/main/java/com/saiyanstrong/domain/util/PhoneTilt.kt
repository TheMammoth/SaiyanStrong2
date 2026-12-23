package com.saiyanstrong.domain.util

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * How the phone is held while filming, from gravity along its own axes (x right, y up, z out of the screen).
 *
 * @param upDownDeg how far the camera points above or below the horizon: makes the lift look shorter.
 * @param sidewaysDeg how far the picture is turned from upright (portrait or landscape): reads as bar drift,
 * so its limit is stricter.
 */
data class PhoneTilt(val upDownDeg: Double, val sidewaysDeg: Double) {

    val isUpDownOk: Boolean get() = upDownDeg < MAX_UP_DOWN_DEG
    val isSidewaysOk: Boolean get() = sidewaysDeg < MAX_SIDEWAYS_DEG

    /** The hint on the camera screen. */
    fun label(): String = when {
        !isUpDownOk -> "Phone tilted ${upDownDeg.roundToInt()}° up or down"
        !isSidewaysOk -> "Phone tilted ${sidewaysDeg.roundToInt()}° sideways"
        else -> "Phone level"
    }

    companion object {
        const val MAX_UP_DOWN_DEG = 10.0
        const val MAX_SIDEWAYS_DEG = 3.0

        /** Null without a usable reading. */
        fun fromGravity(x: Double, y: Double, z: Double): PhoneTilt? {
            val total = sqrt(x * x + y * y + z * z)
            if (total < 1.0) return null
            val upDownDeg = Math.toDegrees(asin((abs(z) / total).coerceAtMost(1.0)))
            // Lying nearly flat, "sideways" means nothing.
            if (hypot(x, y) < 0.2 * total) return PhoneTilt(upDownDeg, 0.0)
            val turn = abs(Math.toDegrees(atan2(x, y))) % 90.0
            return PhoneTilt(upDownDeg, minOf(turn, 90.0 - turn))
        }
    }
}
