package com.saiyanstrong.util.barpath

import com.saiyanstrong.domain.model.BarPathSample
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * From the followed plate's centre to the biggest one's, on every frame: [slope] × the position, plus ([x],[y]) (video
 * px). A plate in front is nearer to the camera and moves a little more, so the slope is a bit under 1 then.
 */
data class PlateLine(val slope: Double, val x: Double, val y: Double) {
    fun at(followedX: Double, followedY: Double): Pair<Double, Double> = (slope * followedX + x) to (slope * followedY + y)

    /** The line for positions that must be moved by ([dx],[dy]) first. */
    fun afterMove(dx: Double, dy: Double) = copy(x = x + slope * dx, y = y + slope * dy)

    /** The same slope, through the pair [followed] → [biggest]. */
    fun through(followed: Pair<Double, Double>, biggest: Pair<Double, Double>) =
        copy(x = biggest.first - slope * followed.first, y = biggest.second - slope * followed.second)
}

/** The followed plate's centre and the biggest one's on the same frame. */
data class PlatePair(val followed: Pair<Double, Double>, val biggest: Pair<Double, Double>)

/**
 * One line through [pairs] (docs/plate_tracking_spec.md, step 4), without the outliers. Both plates sit on one bar, so x
 * and y share the slope. Null when the bar moves too little for one ([minSpread] px around its middle place), with too
 * few frames, or when the slope is impossible for two plates on a bar.
 */
fun fitPlateLine(pairs: List<PlatePair>, minSpread: Double): PlateLine? {
    var used = pairs
    var line: PlateLine? = null
    repeat(FIT_ROUNDS) {
        if (used.size < MIN_PAIRS) return null
        val fit = fitOnce(used, minSpread) ?: return null
        val apart = pairs.map { pair ->
            val (x, y) = fit.at(pair.followed.first, pair.followed.second)
            hypot(pair.biggest.first - x, pair.biggest.second - y)
        }
        val limit = max(OUTLIER_PX, OUTLIER_FACTOR * median(apart))
        used = pairs.filterIndexed { i, _ -> apart[i] <= limit }
        line = fit
    }
    return line?.takeIf { it.slope in MIN_SLOPE..MAX_SLOPE }
}

private fun fitOnce(pairs: List<PlatePair>, minSpread: Double): PlateLine? {
    val fromX = pairs.map { it.followed.first }.average()
    val fromY = pairs.map { it.followed.second }.average()
    val toX = pairs.map { it.biggest.first }.average()
    val toY = pairs.map { it.biggest.second }.average()
    val spread = pairs.sumOf { (it.followed.first - fromX).let { d -> d * d } + (it.followed.second - fromY).let { d -> d * d } }
    if (sqrt(spread / pairs.size) < minSpread) return null
    val together = pairs.sumOf {
        (it.followed.first - fromX) * (it.biggest.first - toX) + (it.followed.second - fromY) * (it.biggest.second - toY)
    }
    val slope = together / spread
    return PlateLine(slope, toX - slope * fromX, toY - slope * fromY)
}

private const val FIT_ROUNDS = 3
private const val MIN_PAIRS = 6
private const val OUTLIER_PX = 2.0
private const val OUTLIER_FACTOR = 3.0
private const val MIN_SLOPE = 0.85
private const val MAX_SLOPE = 1.1

/** The same track for the point that [line] leads to: the middle of the biggest plate. The camera-corrected position moves with it. */
fun shiftTrack(samples: List<BarPathSample>, line: PlateLine): List<BarPathSample> = samples.map { s ->
    val (x, y) = line.at(s.xPx, s.yPx)
    val (moveX, moveY) = s.homography?.let { h ->
        val from = Homography.apply(h, s.xPx, s.yPx)
        val to = Homography.apply(h, x, y)
        (to.first - from.first) to (to.second - from.second)
    } ?: ((x - s.xPx) to (y - s.yPx))
    val other = if (s.otherXPx != null && s.otherYPx != null) line.at(s.otherXPx, s.otherYPx) else null
    s.copy(
        xPx = x, yPx = y, stableXPx = s.stableXPx?.plus(moveX), stableYPx = s.stableYPx?.plus(moveY),
        otherXPx = other?.first, otherYPx = other?.second,
    )
}
