package com.zudon.app.domain.util

import com.zudon.app.domain.model.PlateTilt
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Camera angle from the plate's outline: a round plate seen at an angle is an ellipse. Pure — unit-tested. */
object PlateTiltCalculator {

    /** Below this the angle is mostly measuring noise (1 px on the rim can read as 5–6°). */
    const val MIN_ANGLE_DEG = 10.0

    /** Above this a result is "estimated". */
    const val ESTIMATED_ABOVE_DEG = 15.0

    /** Above this the plate check says that the camera was too far off the side. Never tested beyond it. */
    const val TOO_FAR_OFF_ABOVE_DEG = 30.0

    private const val MIN_VERTICAL_FACTOR = 0.7

    /**
     * The tilt of an outline [width] × [height] turned by [rotationDeg]; null when it is square on
     * (under [MIN_ANGLE_DEG]). The longest axis is the plate's true size, so the vertical factor is
     * area / (horizontal extent × longest axis): height/width for a pure up/down tilt, 1 for a pure turn.
     */
    fun compute(width: Double, height: Double, rotationDeg: Double = 0.0): PlateTilt? {
        val longest = max(width, height)
        val shortest = min(width, height)
        if (shortest <= 0.0) return null
        val angleDeg = Math.toDegrees(acos(shortest / longest))
        if (angleDeg < MIN_ANGLE_DEG) return null
        val turn = Math.toRadians(rotationDeg)
        val horizontalExtent = hypot(width * cos(turn), height * sin(turn))
        val verticalFactor = width * height / (horizontalExtent * longest)
        return PlateTilt(angleDeg, verticalFactor.coerceIn(MIN_VERTICAL_FACTOR, 1.0))
    }
}
