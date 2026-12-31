package com.zudon.app.domain.util

import kotlin.math.max

/**
 * The bar's speed to read peaks and slow places from, and to draw: a Butterworth filter of [CUTOFF_HZ] over the raw
 * height. The track is cut where the plate was lost for longer than [MAX_GAP_MS], and every part is filtered on its own. Pure.
 */
internal object SpeedCurve {
    /** The final cutoff, after the way forwards and the way back. */
    const val CUTOFF_HZ = 5.0
    const val MAX_GAP_MS = 200.0
    /** A shorter part keeps the speed of the normal smoothing. */
    const val MIN_PART_MS = 200.0
    /** At very low frame rates only more than this many frame times are a gap. */
    private const val GAP_FRAMES = 1.5
    /** Rounding: a frame that is on the grid stays on it. */
    private const val SLACK_MS = 1e-6

    /** [isMeasured] is false inside a gap: nothing there may become a peak or a slow place. */
    class Curve(val velocityMs: DoubleArray, val isMeasured: BooleanArray)

    /**
     * [heightM] = the raw height on the even [gridMs], [normalMs] = the speed of the normal smoothing there, used where
     * the filter isn't possible. [measuredMs] = the times of the real frames, sorted.
     */
    fun of(gridMs: DoubleArray, heightM: DoubleArray, normalMs: DoubleArray, measuredMs: DoubleArray, intervalMs: Double): Curve {
        val gap = max(MAX_GAP_MS, GAP_FRAMES * intervalMs)
        val starts = listOf(0) + (1 until measuredMs.size).filter { measuredMs[it] - measuredMs[it - 1] > gap }
        val framesPerSecond = 1000.0 / intervalMs
        val filter = if (ZeroLagButterworth.isPossible(framesPerSecond, CUTOFF_HZ)) ZeroLagButterworth(framesPerSecond, CUTOFF_HZ) else null
        val velocity = normalMs.copyOf()
        val isMeasured = BooleanArray(gridMs.size)
        starts.forEachIndexed { k, start ->
            val from = measuredMs[start]
            val to = measuredMs[(starts.getOrNull(k + 1) ?: measuredMs.size) - 1]
            val places = gridMs.indices.filter { gridMs[it] >= from - SLACK_MS && gridMs[it] <= to + SLACK_MS }
            places.forEach { isMeasured[it] = true }
            if (filter == null || places.size < 3 || to - from < MIN_PART_MS) return@forEachIndexed
            slopes(filter.filter(heightM.sliceArray(places.first()..places.last())), intervalMs).copyInto(velocity, places.first())
        }
        return Curve(velocity, isMeasured)
    }

    /** Speed from the two neighbours; at the ends from the only one. */
    private fun slopes(heightM: DoubleArray, intervalMs: Double): DoubleArray = DoubleArray(heightM.size) { i ->
        val before = (i - 1).coerceAtLeast(0)
        val after = (i + 1).coerceAtMost(heightM.lastIndex)
        (heightM[after] - heightM[before]) / ((after - before) * intervalMs / 1000.0)
    }
}
