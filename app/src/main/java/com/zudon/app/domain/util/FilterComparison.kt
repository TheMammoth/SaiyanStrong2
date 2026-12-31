package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** One filter's numbers for one rep. Null = this filter doesn't have it. Times are video time (ms). */
data class FilterRow(
    val name: String,
    val meanMs: Double?,
    val peakMs: Double?,
    val romCm: Double?,
    /** The start and end this filter would find by itself. */
    val ownStartMs: Double?,
    val ownEndMs: Double?,
)

/** One rep: the start and end that today's method found, and with them every filter's numbers. */
data class FilterRep(
    val index: Int,
    val startMs: Double,
    val endMs: Double,
    val rows: List<FilterRow>,
    /** Part of the lift wasn't measured. */
    val hasGap: Boolean,
    val isStartHidden: Boolean,
    val isEndHidden: Boolean,
)

/** The Savitzky-Golay filter used up to v0.170.4 next to the Butterworth filters, for every rep. The normal app reads its peaks at 5 Hz now. */
data class FilterTable(
    val reps: List<FilterRep>,
    /** Null = the bar never stands still long enough. */
    val noiseMm: Double?,
    val framesPerSecond: Double,
    /** Gaps over 0.2 s. */
    val gapCount: Int,
    val longestGapMs: Double,
)

/** Works out the [FilterTable] of a cleaned track. Debug app only; the numbers of a result never come from here. Pure. */
object FilterComparison {
    const val OLD = "old SG"
    /** Its lighter window for the peak of a lift shorter than [OLD_FAST_LIFT_MS]. */
    private const val OLD_LIGHT_WINDOW_SECONDS = 0.15
    private const val OLD_FAST_LIFT_MS = 1500
    private val FIXED_CUTOFFS_HZ = listOf(4.0, 5.0, 6.0)

    /** Today's filter spreads what happens at a gap over half its window. */
    private const val GAP_EDGE_MS = BarSignalBuilder.SG_WINDOW_SECONDS * 1000 / 2

    /** Null = no reps. */
    fun of(samples: List<BarPathSample>, metersPerPixel: Double): FilterTable? {
        val today = BarSignalBuilder.build(samples, metersPerPixel) ?: return null
        val parts = TrackParts.of(samples, metersPerPixel) ?: return null
        val detection = VideoRepDetector.detect(today)
        val metrics = RepMetricsCalculator.compute(today, detection)
        if (metrics.isEmpty()) return null

        val automaticHz = parts.automaticCutoffHz()
        val filters = FIXED_CUTOFFS_HZ.map { "BW %.1f Hz".format(java.util.Locale.US, it) to it } + (
            "auto %.1f Hz%s".format(java.util.Locale.US, automaticHz ?: TrackParts.FALLBACK_CUTOFF_HZ, if (automaticHz == null) "*" else "")
                to (automaticHz ?: TrackParts.FALLBACK_CUTOFF_HZ)
            )
        val filtered = filters.map { (name, cutoffHz) -> Filtered(name, parts.filter(cutoffHz)) }
        val oldLight = oldLightVelocity(samples, metersPerPixel, today)
        val reps = detection.reps.zip(metrics).mapIndexed { i, (rep, m) ->
            val (startMs, endMs) = RepMetricsCalculator.liftTimes(today, rep)
            val lift = startMs..endMs
            val oldLine = if (endMs.toLong() - startMs.toLong() < OLD_FAST_LIFT_MS) oldLight else today.velocityMs
            val oldPeakMs = (rep.liftOffIndex..RepMetricsCalculator.concentricEnd(today, rep)).maxOf { oldLine[it] }
            FilterRep(
                index = i + 1, startMs = startMs, endMs = endMs,
                rows = listOf(FilterRow(OLD, m.meanConcentricVelocityMs, oldPeakMs, m.romCm, startMs, endMs)) +
                    filtered.map { it.row(today, rep, lift, detection.calibration.liftOffThresholdM) },
                hasGap = parts.gaps.any { it.touches(lift) },
                isStartHidden = parts.gaps.any { it.touches(startMs - GAP_EDGE_MS..startMs + GAP_EDGE_MS) },
                isEndHidden = parts.gaps.any { it.touches(endMs - GAP_EDGE_MS..endMs + GAP_EDGE_MS) }
            )
        }
        return FilterTable(reps, noiseMm(samples, metersPerPixel, today), parts.framesPerSecond, parts.gaps.size, parts.longestGapMs)
    }

    /** The old light smoothing of the raw height, at the times of [today]. */
    private fun oldLightVelocity(samples: List<BarPathSample>, metersPerPixel: Double, today: BarSignal): DoubleArray {
        val measured = samples.filter { !it.interpolated }.sortedBy { it.timestampMs }.distinctBy { it.timestampMs }
        val correction = PathCorrection.of(measured)
        val t = DoubleArray(measured.size) { measured[it].timestampMs.toDouble() }
        val height = DoubleArray(measured.size) { -correction.down(measured[it].referenceXPx, measured[it].referenceYPx) * metersPerPixel }
        return SavitzkyGolayFilter.smoothWithVelocity(
            BarSignalBuilder.interpolate(t, height, today.tMs).toList(), today.tMs.toList(),
            BarSignalBuilder.sgWindow(today.intervalMs, OLD_LIGHT_WINDOW_SECONDS)
        ).second.toDoubleArray()
    }

    /** One filter over the whole video, with the reps it finds by itself. */
    private class Filtered(val name: String, val track: FilteredTrack?) {
        private val ownLifts: List<Pair<Double, Double>> =
            track?.let { t -> VideoRepDetector.detect(t.signal).reps.map { RepMetricsCalculator.liftTimes(t.signal, it) } }.orEmpty()

        /** The numbers between the start and end of [rep], which come from [today]. */
        fun row(today: BarSignal, rep: DetectedRep, lift: ClosedFloatingPointRange<Double>, movedM: Double): FilterRow {
            if (track == null) return FilterRow(name, null, null, null, null, null)
            val signal = track.signal
            fun heightAt(places: List<Int>): List<Double> =
                BarSignalBuilder.interpolate(signal.tMs, signal.heightM, DoubleArray(places.size) { today.tMs[places[it]] }).toList()

            val floorM = VideoRepDetector.median(heightAt(VideoRepDetector.floorPlaces(today, rep.liftOffIndex, movedM)))
            val romM = heightAt(listOf(RepMetricsCalculator.concentricEnd(today, rep))).single() - floorM
            val seconds = (lift.endInclusive - lift.start) / 1000.0
            val own = ownLifts.maxByOrNull { overlapMs(it, lift) }?.takeIf { overlapMs(it, lift) > 0 }
            return FilterRow(
                name,
                meanMs = if (seconds > 0) romM / seconds else null,
                peakMs = signal.tMs.indices.filter { track.isMeasured[it] && signal.tMs[it] in lift }.maxOfOrNull { signal.velocityMs[it] },
                romCm = romM * 100.0,
                ownStartMs = own?.first, ownEndMs = own?.second
            )
        }

        private fun overlapMs(own: Pair<Double, Double>, lift: ClosedFloatingPointRange<Double>) =
            min(own.second, lift.endInclusive) - max(own.first, lift.start)
    }

    private fun ClosedFloatingPointRange<Double>.touches(other: ClosedFloatingPointRange<Double>) =
        start <= other.endInclusive && endInclusive >= other.start

    /** Half a second of a still bar is enough to measure the noise. */
    private const val STILL_WINDOW_MS = 500.0
    private const val MIN_STILL_FRAMES = 10

    /**
     * How much the raw height shakes while the bar is still (mm, standard deviation), after taking away a slow drift.
     * The middle one of all half seconds, so a single nudge doesn't count.
     */
    internal fun noiseMm(samples: List<BarPathSample>, metersPerPixel: Double, today: BarSignal): Double? {
        val correction = PathCorrection.of(samples)
        val measured = samples.filter { !it.interpolated }.sortedBy { it.exactMs }
        val results = ArrayList<Double>()
        var from = 0
        while (from < today.size) {
            var to = from
            while (to < today.size && abs(today.velocityMs[to]) < VideoRepDetector.STILL_VELOCITY_MS) to++
            // Today's filter makes the edges of a movement look still.
            var windowStart = today.tMs[from] + GAP_EDGE_MS
            val stillEnd = today.tMs[max(from, to - 1)] - GAP_EDGE_MS
            while (windowStart + STILL_WINDOW_MS <= stillEnd) {
                val window = measured.filter { it.exactMs >= windowStart && it.exactMs < windowStart + STILL_WINDOW_MS }
                if (window.size >= MIN_STILL_FRAMES) results += shakeM(
                    window.map { it.exactMs - windowStart },
                    window.map { -correction.down(it.stableXPx ?: it.xPx, it.stableYPx ?: it.yPx) * metersPerPixel }
                )
                windowStart += STILL_WINDOW_MS
            }
            from = to + 1
        }
        return if (results.isEmpty()) null else VideoRepDetector.median(results) * 1000.0
    }

    /** The standard deviation around the best straight line. */
    private fun shakeM(t: List<Double>, height: List<Double>): Double {
        val meanT = t.average()
        val meanHeight = height.average()
        val slope = t.indices.sumOf { (t[it] - meanT) * (height[it] - meanHeight) } / t.sumOf { (it - meanT) * (it - meanT) }
        return sqrt(t.indices.sumOf { i -> (height[i] - meanHeight - slope * (t[i] - meanT)).let { it * it } } / (t.size - 2))
    }
}
