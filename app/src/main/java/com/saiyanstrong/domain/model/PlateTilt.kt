package com.saiyanstrong.domain.model

/**
 * How far the camera was from square on to the plate, read from the plate's outline.
 *
 * @param angleDeg angle between the camera's view and the bar's axis (sideways and up/down together).
 * @param verticalFactor how much shorter vertical travel looks in the picture (1 = true length). Only an
 * up/down tilt shortens it; a camera turned sideways leaves it at 1.
 */
data class PlateTilt(val angleDeg: Double, val verticalFactor: Double)
