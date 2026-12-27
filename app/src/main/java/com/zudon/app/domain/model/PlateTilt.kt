package com.zudon.app.domain.model

import kotlin.math.cos

/**
 * How far the camera was from square on to the plate, read from the plate's outline.
 *
 * @param angleDeg angle between the camera's view and the bar's axis (sideways and up/down together).
 * @param verticalFactor how much shorter vertical travel looks in the picture (1 = true length). Only an
 * up/down tilt shortens it; a camera turned sideways leaves it at 1.
 */
data class PlateTilt(val angleDeg: Double, val verticalFactor: Double) {
    /**
     * How much shorter sideways travel looks in the picture (1 = true length). Only a camera turned sideways shortens
     * it. Never saved: [verticalFactor] × this = shortest / longest axis of the outline = cos([angleDeg]).
     */
    val horizontalFactor: Double
        get() = (cos(Math.toRadians(angleDeg)) / verticalFactor).coerceIn(MIN_HORIZONTAL_FACTOR, 1.0)

    private companion object {
        const val MIN_HORIZONTAL_FACTOR = 0.7
    }
}
