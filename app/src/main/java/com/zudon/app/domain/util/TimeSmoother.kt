package com.zudon.app.domain.util

import kotlin.math.min

/** Smooths something that only moves slowly, given once per frame. Single wrong frames don't pull it along. Pure. */
internal object TimeSmoother {
    /** The smoothing window: real time, so the same at 30, 60 and 120 fps. */
    const val WINDOW_SECONDS = 0.8
    private const val MEDIAN_REACH = 2
    /** With fewer frames there is nothing to smooth. */
    const val MIN_FRAMES = 3

    /**
     * The median of 5 frames, then a Savitzky-Golay fit over [WINDOW_SECONDS]. Only the frames of [isValid] count (at least
     * [MIN_FRAMES]); the others get what lies between their neighbours. The slow movement is taken away before the median that
     * counts: on something that moves, one wrong frame would move a median by a whole frame's way.
     */
    fun smooth(tMs: DoubleArray, values: DoubleArray, isValid: BooleanArray, intervalMs: Double): DoubleArray {
        val slow = fit(tMs, filled(tMs, withoutOutliers(values, isValid), isValid), intervalMs)
        val rest = DoubleArray(values.size) { values[it] - slow[it] }
        val cleaned = filled(tMs, withoutOutliers(rest, isValid), isValid)
        return fit(tMs, DoubleArray(values.size) { slow[it] + cleaned[it] }, intervalMs)
    }

    /** The fit alone. Both ends are lengthened by turning the values around the end point, so nothing bends away there. */
    private fun fit(tMs: DoubleArray, filled: DoubleArray, intervalMs: Double): DoubleArray {
        val window = BarSignalBuilder.sgWindow(intervalMs, WINDOW_SECONDS)
        val padding = min(window / 2, filled.lastIndex)
        if (padding < 2) return filled
        val first = endPoint(tMs, filled, 0..padding, tMs.first())
        val last = endPoint(tMs, filled, filled.lastIndex - padding..filled.lastIndex, tMs.last())
        fun <T> lengthened(before: (Int) -> T, at: (Int) -> T, after: (Int) -> T): List<T> =
            (padding downTo 1).map(before) + filled.indices.map(at) + (1..padding).map { after(filled.lastIndex - it) }
        return SavitzkyGolayFilter.smoothWithVelocity(
            positions = lengthened({ 2 * first - filled[it] }, { filled[it] }, { 2 * last - filled[it] }),
            timestamps = lengthened({ 2 * tMs.first() - tMs[it] }, { tMs[it] }, { 2 * tMs.last() - tMs[it] }),
            windowSize = window
        ).first.subList(padding, padding + filled.size).toDoubleArray()
    }

    /** [values] with the frames that don't count on a straight line between those that do. */
    fun filled(tMs: DoubleArray, values: DoubleArray, isValid: BooleanArray): DoubleArray {
        val valid = values.indices.filter { isValid[it] }
        if (valid.size == values.size) return values
        if (valid.size < 2) return DoubleArray(values.size) { values[valid.firstOrNull() ?: it] }
        return BarSignalBuilder.interpolate(
            DoubleArray(valid.size) { tMs[valid[it]] }, DoubleArray(valid.size) { values[valid[it]] }, tMs
        )
    }

    private fun withoutOutliers(values: DoubleArray, isValid: BooleanArray): DoubleArray {
        val valid = values.indices.filter { isValid[it] }
        val result = values.copyOf()
        valid.forEachIndexed { place, i ->
            val reach = minOf(MEDIAN_REACH, place, valid.lastIndex - place)
            result[i] = VideoRepDetector.median((place - reach..place + reach).map { values[valid[it]] })
        }
        return result
    }

    /** Where the straight line through the values of [range] is at [atMs]. */
    private fun endPoint(tMs: DoubleArray, values: DoubleArray, range: IntRange, atMs: Double): Double {
        val (slope, meanT, meanValue) = line(tMs, values, range)
        return meanValue + slope * (atMs - meanT)
    }

    /** How fast [values] change around every frame, per second: a straight line through [reach] frames on both sides. */
    fun slopes(tMs: DoubleArray, values: DoubleArray, reach: Int): DoubleArray = DoubleArray(values.size) { i ->
        line(tMs, values, (i - reach).coerceAtLeast(0)..(i + reach).coerceAtMost(values.lastIndex)).first * 1000.0
    }

    /** Slope per ms, middle time and middle value. */
    private fun line(tMs: DoubleArray, values: DoubleArray, range: IntRange): Triple<Double, Double, Double> {
        val meanT = range.sumOf { tMs[it] } / range.count()
        val meanValue = range.sumOf { values[it] } / range.count()
        val spread = range.sumOf { (tMs[it] - meanT) * (tMs[it] - meanT) }
        val slope = if (spread > 0.0) range.sumOf { (tMs[it] - meanT) * (values[it] - meanValue) } / spread else 0.0
        return Triple(slope, meanT, meanValue)
    }
}
