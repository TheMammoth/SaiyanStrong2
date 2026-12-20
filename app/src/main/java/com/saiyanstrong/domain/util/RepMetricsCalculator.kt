package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Per-rep metrics from a [BarSignal] and its [RepDetection]. Pure — unit-tested. */
object RepMetricsCalculator {
    /** The concentric ends at the first sample after peak velocity below this (m/s). */
    const val CONCENTRIC_END_VELOCITY_MS = 0.05
    /** The bar is lowering while velocity is below −this (m/s). */
    const val LOWERING_VELOCITY_MS = 0.05
    /** The sticking point is searched in this fraction of the first-peak → concentric-end span. */
    const val STICKING_SEARCH_FRACTION = 0.6
    /** A dip/second peak must differ from its neighbour peak/dip by at least this (m/s). */
    const val MIN_DIP_MS = 0.02
    /** Stored series context around the rep (ms). */
    const val SERIES_LEAD_MS = 500.0
    const val SERIES_TAIL_MS = 300.0

    fun compute(signal: BarSignal, detection: RepDetection): List<RepMetrics> =
        detection.reps.map { compute(signal, it, detection.concentricFirst) }

    fun compute(signal: BarSignal, rep: DetectedRep, concentricFirst: Boolean): RepMetrics {
        val t = signal.tMs
        val v = signal.velocityMs
        val n = signal.size
        fun height(i: Int) = signal.heightM[i] - rep.floorM
        val liftOff = rep.liftOffIndex
        val boundEnd = rep.nextValleyIndex ?: (n - 1)

        val peakVel = (liftOff..rep.peakIndex).maxBy { v[it] }
        val concentricEnd = ((peakVel + 1)..boundEnd).firstOrNull { v[it] < CONCENTRIC_END_VELOCITY_MS } ?: rep.peakIndex
        val rom = height(concentricEnd)
        val loweringAfter = ((concentricEnd + 1)..boundEnd).firstOrNull { v[it] < -LOWERING_VELOCITY_MS }
        val lockoutEnd = loweringAfter?.minus(1) ?: boundEnd
        val fullLockout = (liftOff..max(liftOff, lockoutEnd)).maxOf { height(it) }
        val concentricSeconds = (t[concentricEnd] - t[liftOff]) / 1000.0

        val sticking = stickingPoint(v, liftOff, concentricEnd)
        val secondPeak = sticking?.let { s ->
            ((s + 1)..concentricEnd).maxByOrNull { v[it] }?.takeIf { v[it] > v[s] + MIN_DIP_MS }
        }

        val x0 = signal.xM[liftOff]
        val drift = (liftOff..concentricEnd).map { signal.xM[it] - x0 }

        // Lowering phase: after the lift for a deadlift, before it for squat/bench.
        val lowering: IntRange? = if (concentricFirst) {
            loweringAfter?.let { start ->
                var end = start
                while (end + 1 <= boundEnd && v[end + 1] < -LOWERING_VELOCITY_MS) end++
                start..end
            }
        } else {
            ((rep.previousPeakIndex ?: 0)..liftOff).lastOrNull { v[it] < -LOWERING_VELOCITY_MS }?.let { end ->
                var start = end
                while (start - 1 >= 0 && v[start - 1] < -LOWERING_VELOCITY_MS) start--
                start..end
            }
        }

        val lead = (SERIES_LEAD_MS / signal.intervalMs).roundToInt()
        val tail = (SERIES_TAIL_MS / signal.intervalMs).roundToInt()
        val seriesStart = max(0, min(lowering?.first ?: liftOff, liftOff) - lead)
        val seriesEnd = min(n - 1, max(lowering?.last ?: concentricEnd, lockoutEnd) + tail)

        fun at(i: Int) = VelocityAtHeight(v[i], height(i) * 100.0, t[i].toLong())
        return RepMetrics(
            liftOffMs = t[liftOff].toLong(),
            concentricEndMs = t[concentricEnd].toLong(),
            romCm = rom * 100.0,
            fullLockoutCm = fullLockout * 100.0,
            meanConcentricVelocityMs = if (concentricSeconds > 0) rom / concentricSeconds else 0.0,
            peakVelocity = at(peakVel),
            stickingPoint = sticking?.let(::at),
            secondPeak = secondPeak?.let(::at),
            driftMinCm = drift.min() * 100.0,
            driftMaxCm = drift.max() * 100.0,
            eccentricDurationMs = lowering?.let { (t[it.last] - t[it.first]).toLong() },
            peakEccentricVelocityMs = lowering?.let { r -> r.maxOf { -v[it] } },
            series = (seriesStart..seriesEnd).map { i ->
                SeriesPoint(t[i].toLong(), height(i), v[i], signal.xM[i] - x0)
            },
            eccentricStartMs = lowering?.let { t[it.first].toLong() },
        )
    }

    /**
     * Slowest point between the first velocity peak after lift-off and [concentricEnd], searched in
     * the first 60% of that span. Must be a real dip (a local minimum ≥ 0.02 m/s below the first
     * peak) — a bar that just decelerates to the top has no sticking point.
     */
    internal fun stickingPoint(v: DoubleArray, liftOff: Int, concentricEnd: Int): Int? {
        val firstPeak = ((liftOff + 1) until concentricEnd).firstOrNull { v[it] >= v[it - 1] && v[it] > v[it + 1] }
            ?: return null
        val searchEnd = firstPeak + (STICKING_SEARCH_FRACTION * (concentricEnd - firstPeak)).toInt()
        val dip = ((firstPeak + 1) until searchEnd).minByOrNull { v[it] } ?: return null
        val isLocalMin = v[dip] < v[dip - 1] && v[dip] <= v[dip + 1]
        return dip.takeIf { isLocalMin && v[dip] < v[firstPeak] - MIN_DIP_MS }
    }
}
