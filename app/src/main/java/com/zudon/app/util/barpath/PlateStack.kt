package com.zudon.app.util.barpath

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Several plates next to each other, seen at an angle: ONE plate swept along the bar (docs/stacked_plates). Half an oval
 * at each end, straight in between. Centre ([x],[y]), [a] = half axis along the bar, [b] = the other one, turned by
 * [rotation] (radians), [length] = how far the ends are apart (px). Length 0 = a plain [PlateOutline].
 */
data class PlateStack(val x: Double, val y: Double, val a: Double, val b: Double, val rotation: Double, val length: Double) {

    /** The plate's true diameter in px, as with an oval: its longest axis. */
    val diameterPx: Double get() = 2 * max(a, b)

    /** How many px 45 cm of vertical travel are (with a 45 cm plate). */
    val verticalPx: Double get() = 2 * a * b / hypot(a * cos(rotation), b * sin(rotation))

    /** Only to tell that it's seen at an angle: [a] and [length] can trade places, so it comes out too big. */
    val angleDeg: Double get() = Math.toDegrees(acos(min(a, b) / max(a, b)))

    /** One plate of it, at its middle. */
    val plate: PlateOutline get() = PlateOutline(x, y, a, b, rotation)

    /** The plain oval that is as wide and as high as the whole stack. */
    val around: PlateOutline get() = PlateOutline(x, y, a + length / 2, b, rotation)

    fun scaled(factor: Double) = PlateStack(x * factor, y * factor, a * factor, b * factor, rotation, length * factor)

    /** What the search may try. [maxRadius] = the biggest plate that fits this picture. */
    internal fun isPossible(maxRadius: Double): Boolean =
        length in 0.0..MAX_LENGTH * b && a > MIN_WIDTH * b && a <= MAX_WIDTH * b && abs(rotation) < MAX_TURN && b < maxRadius

    internal fun shape() = OutlineShape(a, b, rotation, length = length)

    internal companion object {
        /** The longest stack, and the narrowest and widest plate in it, as shares of [b]. */
        const val MAX_LENGTH = 0.8
        const val MIN_WIDTH = 0.4
        const val MAX_WIDTH = 1.03
        /** The bar is never steeper than this in the picture (radians). */
        const val MAX_TURN = 0.7
        /** The biggest [b], as a share of the picture's shorter side. */
        const val MAX_RADIUS = 0.32
    }
}
