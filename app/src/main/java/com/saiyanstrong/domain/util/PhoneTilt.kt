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
 * @param upDownDeg how far the back camera points below (+) or above (−) the horizon: makes the lift look shorter.
 * @param sidewaysDeg how far the phone is turned left (+, counter-clockwise as you look at the screen) or right (−)
 * from upright (portrait or landscape): reads as bar drift, so its limit is stricter.
 */
data class PhoneTilt(val upDownDeg: Double, val sidewaysDeg: Double) {

    val isUpDownOk: Boolean get() = abs(upDownDeg) < MAX_UP_DOWN_DEG
    val isSidewaysOk: Boolean get() = abs(sidewaysDeg) < MAX_SIDEWAYS_DEG

    /** What to do to get the phone level, one hint per direction; empty when it is level. */
    fun corrections(): List<String> = listOfNotNull(
        "Turn the phone ${abs(sidewaysDeg).roundToInt()}° ${if (sidewaysDeg > 0) "right ↻" else "left ↺"}".takeIf { !isSidewaysOk },
        "Point the camera ${abs(upDownDeg).roundToInt()}° ${if (upDownDeg > 0) "up ↑" else "down ↓"}".takeIf { !isUpDownOk },
    )

    /** "Phone leaned 5° left, pointed 3° down": how a video was filmed; null when under 1° both ways. */
    fun description(): String? = listOfNotNull(
        "leaned ${abs(sidewaysDeg).roundToInt()}° ${if (sidewaysDeg > 0) "left" else "right"}".takeIf { abs(sidewaysDeg) >= 1.0 },
        "pointed ${abs(upDownDeg).roundToInt()}° ${if (upDownDeg > 0) "down" else "up"}".takeIf { abs(upDownDeg) >= 1.0 },
    ).takeIf { it.isNotEmpty() }?.joinToString(", ", prefix = "Phone ")

    companion object {
        const val MAX_UP_DOWN_DEG = 10.0
        const val MAX_SIDEWAYS_DEG = 3.0

        /** Null without a usable reading. */
        fun fromGravity(x: Double, y: Double, z: Double): PhoneTilt? {
            val total = sqrt(x * x + y * y + z * z)
            if (total < 1.0) return null
            val upDownDeg = Math.toDegrees(asin((z / total).coerceIn(-1.0, 1.0)))
            // Lying nearly flat, "sideways" means nothing.
            if (hypot(x, y) < 0.2 * total) return PhoneTilt(upDownDeg, 0.0)
            val turn = Math.toDegrees(atan2(x, y))
            return PhoneTilt(upDownDeg, turn - 90.0 * (turn / 90.0).roundToInt())
        }
    }
}
