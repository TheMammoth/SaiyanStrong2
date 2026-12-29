package com.zudon.app.util.barpath

import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.util.BodyScale

/**
 * The belt for [BarPathVideoTracker]: only the pattern around it is followed, there is no edge like that of a plate. The tracker
 * works out the size of its pattern from a plate's radius, so that radius is chosen to give [BodyScale.PATTERN_CM] to each side.
 */
internal fun beltMark(belt: BodyPoint, pxPerCm: Double, atMs: Long) = RepMark(
    belt.xPx, belt.yPx, atMs,
    plateRadiusPx = BodyScale.PATTERN_CM * pxPerCm / PlateHubTracker.TEMPLATE_RADIUS_FACTOR,
    maskRadiusPx = BodyScale.MASK_CM * pxPerCm
)
