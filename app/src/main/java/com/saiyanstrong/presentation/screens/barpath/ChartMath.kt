package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.TrackedFrame
import com.saiyanstrong.domain.model.VelocityAtHeight
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Shared time axis of the stacked charts: first to last series sample over all reps (ms). */
internal fun chartTimeRange(reps: List<RepMetrics>): LongRange? {
    val times = reps.flatMap { it.series }.map { it.tMs }
    if (times.size < 2) return null
    val first = times.min()
    val last = times.max()
    return if (last > first) first..last else null
}

/** The series sample a marker belongs to (same time, else nearest) — markers are drawn on it. */
internal fun markerSample(point: VelocityAtHeight, series: List<SeriesPoint>): SeriesPoint? =
    if (point.tMs < 0) null else series.minByOrNull { abs(it.tMs - point.tMs) }

/** The frame of the path the sticking point is drawn on: the nearest to its time. Null = there is none, or its time isn't known. */
internal fun stickingFrameIndex(frames: List<TrackedFrame>, metrics: RepMetrics?): Int? {
    val sticking = metrics?.stickingPoint?.takeIf { it.tMs >= 0 } ?: return null
    return frames.indices.minByOrNull { abs(frames[it].timestampMs - sticking.tMs) }
}

/** What is drawn of each rep's series: only until the next rep's series starts, or two lines run next to each other. */
internal fun chartSeries(reps: List<RepMetrics>): List<List<SeriesPoint>> {
    // Never before the rep's own movement is over: the next series starts half a second before its rep.
    val ends = reps.zipWithNext { rep, next ->
        maxOf(rep.concentricEndMs, rep.eccentricEndMs ?: 0L, next.series.firstOrNull()?.tMs ?: 0L)
    }
    return reps.mapIndexed { i, rep ->
        val from = ends.getOrNull(i - 1) ?: Long.MIN_VALUE
        val until = ends.getOrNull(i) ?: Long.MAX_VALUE
        rep.series.filter { it.tMs in from..<until }
    }
}

/** Y range covering [values] (and 0, so the baseline is always on the chart), padded 5%. */
internal fun chartValueRange(values: List<Double>): ClosedFloatingPointRange<Double> {
    val lo = minOf(0.0, values.minOrNull() ?: 0.0)
    val hi = maxOf(0.0, values.maxOrNull() ?: 0.0)
    val pad = (hi - lo).coerceAtLeast(1e-6) * 0.05
    return (lo - pad)..(hi + pad)
}

private val ROUND_STEPS = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0)

/** Three round numbers, evenly apart, with 0 and all [values] between the first and the last: 0, 30, 60 or -0.6, 0, 0.6. */
internal fun chartLines(values: List<Double>): List<Double> {
    val top = maxOf(0.0, values.maxOrNull() ?: 0.0)
    val bottom = minOf(0.0, values.minOrNull() ?: 0.0)
    val span = top - bottom
    if (span < 1e-6) return listOf(0.0, 0.5, 1.0)
    // The bar at rest is a little above or below 0; that needs no line of its own.
    val high = if (top < 0.05 * span) 0.0 else top
    val low = if (-bottom < 0.05 * span) 0.0 else bottom
    fun first(step: Double) = floor(low / step + 1e-9).toInt()
    fun last(step: Double) = ceil(high / step - 1e-9).toInt()
    val size = 10.0.pow(floor(log10(span)) - 1)
    val step = generateSequence(size) { it * 10 }.flatMap { ten -> ROUND_STEPS.asSequence().map { it * ten } }.first { last(it) - first(it) <= 2 }
    return (first(step)..last(step)).map { it * step }
}

/** A point on the charts. Each has its own shape, so nobody needs the colour. */
internal enum class ChartShape { FASTEST, SLOWED_DOWN, FAST_AGAIN }

internal fun chartPoints(rep: RepMetrics): List<Pair<ChartShape, VelocityAtHeight>> = listOfNotNull(
    ChartShape.FASTEST to rep.peakVelocity,
    rep.stickingPoint?.let { ChartShape.SLOWED_DOWN to it },
    rep.secondPeak?.let { ChartShape.FAST_AGAIN to it },
)

/** The words under the charts of one rep; a line without a shape = there is no such point. */
internal fun chartWords(rep: RepMetrics): List<Pair<ChartShape?, String>> {
    fun VelocityAtHeight.where() = "${formatSpeed(velocityMs)} m/s, ${formatHeightCm(heightCm)} cm up"
    val points = chartPoints(rep).map { (shape, point) ->
        shape to when (shape) {
            ChartShape.FASTEST -> "Fastest: about ${point.where()}"
            ChartShape.SLOWED_DOWN -> "It slowed down here: ${point.where()} (sticking point)"
            ChartShape.FAST_AGAIN -> "Fast again: ${point.where()} (second peak)"
        }
    }
    return if (rep.stickingPoint != null) points else points + (null to "No sticking point: the bar didn't slow down and speed up again.")
}

/** Under the charts of all reps the shapes only get their names. */
internal fun chartWordsForAll(reps: List<RepMetrics>): List<Pair<ChartShape?, String>> {
    val shapes = reps.flatMap { rep -> chartPoints(rep).map { it.first } }.toSet()
    return ChartShape.entries.filter { it in shapes }.map {
        it to when (it) {
            ChartShape.FASTEST -> "Fastest"
            ChartShape.SLOWED_DOWN -> "It slowed down here (sticking point)"
            ChartShape.FAST_AGAIN -> "Fast again (second peak)"
        }
    }
}
