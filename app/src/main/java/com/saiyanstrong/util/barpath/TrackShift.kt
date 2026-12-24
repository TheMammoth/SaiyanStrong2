package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.BarPathSample

/**
 * The same track for a point ([dx],[dy]) video px beside the followed one on every frame: from the plate that was
 * followed to the middle of the biggest one. The camera-corrected position moves with it.
 */
fun shiftTrack(samples: List<BarPathSample>, dx: Double, dy: Double): List<BarPathSample> {
    if (dx == 0.0 && dy == 0.0) return samples
    return samples.map { s ->
        val (moveX, moveY) = s.homography?.let { h ->
            val from = Homography.apply(h, s.xPx, s.yPx)
            val to = Homography.apply(h, s.xPx + dx, s.yPx + dy)
            (to.first - from.first) to (to.second - from.second)
        } ?: (dx to dy)
        s.copy(xPx = s.xPx + dx, yPx = s.yPx + dy, stableXPx = s.stableXPx?.plus(moveX), stableYPx = s.stableYPx?.plus(moveY))
    }
}
