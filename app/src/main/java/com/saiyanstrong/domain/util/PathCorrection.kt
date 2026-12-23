package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BarPathSample
import kotlin.math.cos
import kotlin.math.sin

/**
 * Turns movement in the picture into true sideways and vertical movement: undoes the phone's sideways lean, then
 * stretches the height a camera pointing up or down makes look shorter. Pixels in, pixels out, y down. Pure.
 */
class PathCorrection(sidewaysDeg: Double, private val verticalFactor: Double) {
    private val c = cos(Math.toRadians(sidewaysDeg))
    private val s = sin(Math.toRadians(sidewaysDeg))

    // With the phone turned left by a, "up" in the picture points to (sin a, −cos a).
    fun sideways(dx: Double, dy: Double): Double = dx * c + dy * s
    fun down(dx: Double, dy: Double): Double = (dy * c - dx * s) / verticalFactor

    companion object {
        /** The measured lean of an in-app recording replaces the vertical estimate from the plate's outline. */
        fun of(samples: List<BarPathSample>): PathCorrection {
            val first = samples.firstOrNull()
            val lean = first?.phoneLean ?: return PathCorrection(0.0, first?.plateTilt?.verticalFactor ?: 1.0)
            return PathCorrection(lean.sidewaysDeg, cos(Math.toRadians(lean.upDownDeg)).coerceAtLeast(MIN_VERTICAL_FACTOR))
        }

        private const val MIN_VERTICAL_FACTOR = 0.7
    }
}
