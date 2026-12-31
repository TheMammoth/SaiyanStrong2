package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** A track after the Butterworth filter. [isMeasured] is false where a gap was bridged with a straight line. */
class FilteredTrack(val signal: BarSignal, val isMeasured: BooleanArray)

/**
 * The bar's raw way in metres on one even time grid, from the real frame times, cut where the plate was lost for more than
 * [MAX_GAP_MS]. Every part is filtered on its own. Only for the comparison of filters in the debug app. Pure.
 */
class TrackParts private constructor(
    private val grid: DoubleArray,
    private val intervalMs: Double,
    private val parts: List<Part>,
    /** The gaps that were cut out, also one before the first or after the last frame that was measured (ms). */
    val gaps: List<ClosedFloatingPointRange<Double>>,
    /** The longest time without a measured frame, also a short one; 0 = none was missed. */
    val longestGapMs: Double,
) {
    /** Measured frames without a gap. The values start at place [from] of the grid; too short to filter = only [middle] is used. */
    private class Part(val from: Int, val heightM: DoubleArray, val xM: DoubleArray, val isLongEnough: Boolean, val middle: Point)

    private class Point(val tMs: Double, val heightM: Double, val xM: Double)

    val framesPerSecond: Double get() = 1000.0 / intervalMs

    /** Null = this cutoff isn't possible at this frame rate, or no part is long enough. */
    fun filter(cutoffHz: Double): FilteredTrack? {
        if (!ZeroLagButterworth.isPossible(framesPerSecond, cutoffHz) || parts.none { it.isLongEnough }) return null
        val filter = ZeroLagButterworth(framesPerSecond, cutoffHz)
        val height = DoubleArray(grid.size)
        val x = DoubleArray(grid.size)
        val velocity = DoubleArray(grid.size)
        val isMeasured = BooleanArray(grid.size)
        val known = ArrayList<Point>()
        for (part in parts) {
            if (!part.isLongEnough) {
                known += part.middle
                continue
            }
            val partHeight = filter.filter(part.heightM)
            val partX = filter.filter(part.xM)
            val partVelocity = slopes(partHeight)
            for (i in partHeight.indices) {
                val at = part.from + i
                height[at] = partHeight[i]
                x[at] = partX[i]
                velocity[at] = partVelocity[i]
                isMeasured[at] = true
                known += Point(grid[at], partHeight[i], partX[i])
            }
        }
        val knownT = DoubleArray(known.size) { known[it].tMs }
        val bridgedHeight = BarSignalBuilder.interpolate(knownT, DoubleArray(known.size) { known[it].heightM }, grid)
        val bridgedX = BarSignalBuilder.interpolate(knownT, DoubleArray(known.size) { known[it].xM }, grid)
        val bridgedVelocity = slopes(bridgedHeight)
        for (i in grid.indices) if (!isMeasured[i]) {
            height[i] = bridgedHeight[i]
            x[i] = bridgedX[i]
            velocity[i] = bridgedVelocity[i]
        }
        return FilteredTrack(BarSignal(grid, height, velocity, x, intervalMs), isMeasured)
    }

    /** The cutoff that leaves the most random rest: 4 to 10 Hz, Durbin-Watson closest to 2. Null = can't be told. */
    fun automaticCutoffHz(): Double? {
        val usable = parts.filter { it.isLongEnough }
        if (usable.sumOf { it.heightM.size } < MIN_VALUES_FOR_AUTOMATIC) return null
        return AUTOMATIC_CUTOFFS_HZ.filter { ZeroLagButterworth.isPossible(framesPerSecond, it) }
            .mapNotNull { cutoff ->
                val filter = ZeroLagButterworth(framesPerSecond, cutoff)
                val rests = usable.map { part ->
                    val smooth = filter.filter(part.heightM)
                    DoubleArray(smooth.size) { part.heightM[it] - smooth[it] }
                }
                durbinWatson(rests)?.let { cutoff to it }
            }
            .minByOrNull { (_, value) -> abs(value - 2.0) }?.first
    }

    /** Speed from the two neighbours; at the ends from the only one. */
    private fun slopes(values: DoubleArray): DoubleArray = DoubleArray(values.size) { i ->
        val before = (i - 1).coerceAtLeast(0)
        val after = (i + 1).coerceAtMost(values.lastIndex)
        if (after == before) 0.0 else (values[after] - values[before]) / ((after - before) * intervalMs / 1000.0)
    }

    companion object {
        /** Longer without the plate than this isn't filtered over. */
        const val MAX_GAP_MS = 200.0
        /** A shorter part has no speed of its own: only its middle counts, for the way. */
        const val MIN_PART_MS = 200.0
        const val FALLBACK_CUTOFF_HZ = 6.0
        private const val MIN_VALUES_FOR_AUTOMATIC = 30
        /** More than this many frame times without a measured one = a frame was missed. */
        private const val MISSED_FRAME_FACTOR = 1.5
        private const val MIN_REST_M2 = 1e-18
        private val AUTOMATIC_CUTOFFS_HZ = (8..20).map { it / 2.0 }

        /** Null when fewer than 3 frames were measured. */
        fun of(samples: List<BarPathSample>, metersPerPixel: Double): TrackParts? {
            val all = samples.sortedBy { it.exactMs }.distinctBy { it.exactMs }
            val measured = all.filter { !it.interpolated }
            if (measured.size < 3) return null
            val t = DoubleArray(measured.size) { measured[it].exactMs }
            val interval = BarSignalBuilder.medianInterval(t)
            if (interval <= 0.0) return null
            val origin = measured.first()
            val correction = PathCorrection.of(measured)
            val points = measured.map {
                val dx = (it.stableXPx ?: it.xPx) - (origin.stableXPx ?: origin.xPx)
                val dy = (it.stableYPx ?: it.yPx) - (origin.stableYPx ?: origin.yPx)
                Point(it.exactMs, -correction.down(dx, dy) * metersPerPixel, correction.sideways(dx, dy) * metersPerPixel)
            }
            val grid = DoubleArray(((t.last() - t.first()) / interval + GRID_SLACK).toInt() + 1) { t.first() + it * interval }

            val lostTimes = (listOf(all.first().exactMs) + t.toList() + all.last().exactMs).zipWithNext { a, b -> a..b }
            val pieces = ArrayList<MutableList<Point>>()
            points.forEachIndexed { i, point ->
                if (i == 0 || point.tMs - points[i - 1].tMs > MAX_GAP_MS) pieces += mutableListOf<Point>()
                pieces.last() += point
            }
            return TrackParts(
                grid, interval, pieces.map { part(it, grid, interval) },
                gaps = lostTimes.filter { it.endInclusive - it.start > MAX_GAP_MS },
                longestGapMs = lostTimes.maxOf { it.endInclusive - it.start }.takeIf { it > MISSED_FRAME_FACTOR * interval } ?: 0.0
            )
        }

        private fun part(points: List<Point>, grid: DoubleArray, intervalMs: Double): Part {
            val t = DoubleArray(points.size) { points[it].tMs }
            val from = ceil((t.first() - grid.first()) / intervalMs - GRID_SLACK).toInt()
            val to = floor((t.last() - grid.first()) / intervalMs + GRID_SLACK).toInt().coerceAtMost(grid.lastIndex)
            val times = DoubleArray((to - from + 1).coerceAtLeast(0)) { grid[from + it] }
            return Part(
                from,
                heightM = BarSignalBuilder.interpolate(t, DoubleArray(points.size) { points[it].heightM }, times),
                xM = BarSignalBuilder.interpolate(t, DoubleArray(points.size) { points[it].xM }, times),
                isLongEnough = points.size >= 3 && times.size >= 3 && t.last() - t.first() >= MIN_PART_MS,
                middle = Point(t.average(), points.map { it.heightM }.average(), points.map { it.xM }.average())
            )
        }

        /** Rounding: a frame that is on the grid stays on it. */
        private const val GRID_SLACK = 1e-6

        /** 2 = every value is independent of the one before; near 0 = the rest still has movement in it. */
        internal fun durbinWatson(rests: List<DoubleArray>): Double? {
            val squares = rests.sumOf { part -> part.sumOf { it * it } }
            if (squares < MIN_REST_M2) return null
            val steps = rests.sumOf { part -> (1 until part.size).sumOf { (part[it] - part[it - 1]).let { step -> step * step } } }
            return (steps / squares).takeIf { it.isFinite() }
        }
    }
}
