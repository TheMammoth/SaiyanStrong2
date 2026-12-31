package com.zudon.app.domain.util

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Finds the frames on which the phone really made a quick jolt: the measured camera correction is much faster than the
 * smoothed one, and with the measured one the bar moves more evenly. Then the place in the picture jumped too, and a
 * smoothed correction would show the jolt as bar speed. Pure.
 */
internal object PhoneJolts {
    /** The smoothed correction may miss this much phone speed (m/s) … */
    const val MISSED_SPEED_MS = 0.07
    /** … or this many times what it usually misses in this clip, when the correction is rough. */
    const val TIMES_USUAL = 5.0
    /** Speeds are read over this long on both sides of a frame. */
    const val REACH_MS = 100.0
    private const val MAD_TO_SIGMA = 1.4826

    /** One direction of the picture (px): the bar's [place], the [measured] correction and the [smooth] one. */
    fun find(
        tMs: DoubleArray, place: DoubleArray, measured: DoubleArray, smooth: DoubleArray, intervalMs: Double, metersPerPixel: Double
    ): BooleanArray {
        val size = tMs.size
        val reach = (REACH_MS / intervalMs).roundToInt().coerceAtLeast(2)
        fun speeds(value: (Int) -> Double): DoubleArray =
            TimeSmoother.slopes(tMs, DoubleArray(size) { value(it) * metersPerPixel }, reach)

        val missed = speeds { measured[it] - smooth[it] }
        val usual = VideoRepDetector.median(missed.toList())
        val limit = max(MISSED_SPEED_MS, TIMES_USUAL * MAD_TO_SIGMA * VideoRepDetector.median(missed.map { abs(it - usual) }))
        val fast = missed.indices.filter { abs(missed[it]) > limit }
        val isJolt = BooleanArray(size)
        if (fast.isEmpty()) return isJolt
        val withMeasured = speeds { place[it] + measured[it] }
        val withSmooth = speeds { place[it] + smooth[it] }
        for (i in fast) {
            if (unevenness(withMeasured, i, reach) >= unevenness(withSmooth, i, reach)) continue
            for (near in (i - reach).coerceAtLeast(0)..(i + reach).coerceAtMost(size - 1)) isJolt[near] = true
        }
        return isJolt
    }

    /** How much the speed goes up and down around frame [i]. */
    private fun unevenness(speeds: DoubleArray, i: Int, reach: Int): Double =
        (max(reach, i - 3 * reach)..minOf(speeds.lastIndex - reach, i + 3 * reach)).sumOf {
            val bend = speeds[it + reach] - 2 * speeds[it] + speeds[it - reach]
            bend * bend
        }
}
