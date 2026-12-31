package com.zudon.app.domain.util

import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.SeriesPoint
import com.zudon.app.domain.model.VelocityAtHeight
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Per-rep metrics from a [BarSignal] and its [RepDetection]. Pure — unit-tested. */
object RepMetricsCalculator {
    /** The concentric ends at the first sample after peak velocity below this (m/s) … */
    const val CONCENTRIC_END_VELOCITY_MS = 0.05
    /** … that is less than this below the rep's top (m), or after which it stays that slow: a grind slows down on the way up and goes on. */
    const val CONCENTRIC_END_HEIGHT_M = 0.02
    /** The bar is lowering while velocity is below −this (m/s). */
    const val LOWERING_VELOCITY_MS = 0.05
    /** The lowering runs between a point near its top and one near its bottom, so a pause halfway stays in it. Near = this close (m) … */
    const val LOWERING_EDGE_M = 0.02
    /** … and at the top also this share of the way down: a lifter can stand still a few cm below the top of the lift. */
    const val LOWERING_TOP_FRACTION = 0.20
    /** A dip shallower than this fraction of the first peak's velocity is not a sticking point. */
    const val MIN_DIP_FRACTION = 0.05
    /** After a sticking point the bar gets faster by at least this (m/s) and this share of the rep's peak … */
    const val MIN_RISE_MS = 0.03
    const val MIN_RISE_FRACTION = 0.10
    /** … and reaches at least this share of the rep's peak again. */
    const val FAST_AGAIN_FRACTION = 0.30
    /** The first velocity peak must reach this fraction of the rep's peak (skips lift-off ripples). */
    const val FIRST_PEAK_FRACTION = 0.5
    /** Stored series context around the rep (ms). */
    const val SERIES_LEAD_MS = 500.0
    const val SERIES_TAIL_MS = 300.0

    fun compute(signal: BarSignal, detection: RepDetection): List<RepMetrics> =
        detection.reps.map { compute(signal, it, detection.concentricFirst) }

    /** The place where the lift ends: searched INSIDE the rep's rise (valley → top), never in the rest of the video. */
    internal fun concentricEnd(signal: BarSignal, rep: DetectedRep): Int {
        val v = signal.velocityMs
        val peakVel = (rep.liftOffIndex..rep.peakIndex).maxBy { v[it] }
        val nearTopM = signal.heightM[rep.peakIndex] - CONCENTRIC_END_HEIGHT_M
        val lastFast = (peakVel..rep.peakIndex).lastOrNull { v[it] > CONCENTRIC_END_VELOCITY_MS } ?: peakVel
        return ((peakVel + 1)..rep.peakIndex)
            .firstOrNull { v[it] < CONCENTRIC_END_VELOCITY_MS && (signal.heightM[it] > nearTopM || it > lastFast) } ?: rep.peakIndex
    }

    /** Start and end of the lift (ms): the exact moments the bar passes 0.05 m/s, between two frames. */
    internal fun liftTimes(signal: BarSignal, rep: DetectedRep): Pair<Double, Double> {
        val t = signal.tMs
        val v = signal.velocityMs
        val liftOff = rep.liftOffIndex
        val end = concentricEnd(signal, rep)
        return (crossingMs(t, v, liftOff, liftOff + 1, VideoRepDetector.STILL_VELOCITY_MS) ?: t[liftOff]) to
            (crossingMs(t, v, end - 1, end, CONCENTRIC_END_VELOCITY_MS) ?: t[end])
    }

    fun compute(signal: BarSignal, rep: DetectedRep, concentricFirst: Boolean): RepMetrics {
        val t = signal.tMs
        val v = signal.velocityMs
        val curve = signal.curveVelocityMs
        val isMeasured = signal.isMeasured
        val n = signal.size
        fun height(i: Int) = signal.heightM[i] - rep.floorM
        val liftOff = rep.liftOffIndex
        val boundEnd = rep.nextValleyIndex ?: (n - 1)

        val concentricEnd = concentricEnd(signal, rep)
        val rom = height(concentricEnd)
        val loweringAfter = ((concentricEnd + 1)..boundEnd).firstOrNull { v[it] < -LOWERING_VELOCITY_MS }
        val lockoutEnd = loweringAfter?.minus(1) ?: boundEnd
        val fullLockout = (liftOff..max(liftOff, lockoutEnd)).maxOf { height(it) }
        val (liftOffMs, concentricEndMs) = liftTimes(signal, rep)
        val concentricSeconds = (concentricEndMs - liftOffMs) / 1000.0
        val shownPeak = (liftOff..concentricEnd).filter { isMeasured[it] }.maxByOrNull { curve[it] } ?: (liftOff..concentricEnd).maxBy { v[it] }

        val sticking = stickingPoint(curve, liftOff, concentricEnd, isMeasured)
        // Searched only after the sticking point; no sticking point → no second peak.
        val secondPeak = sticking?.let { s ->
            ((s + 1) until concentricEnd).filter { isMeasured[it] }.maxByOrNull { curve[it] }?.takeIf { curve[it] > curve[s] }
        }

        val x0 = signal.xM[liftOff]
        val drift = (liftOff..concentricEnd).map { signal.xM[it] - x0 }

        val lowering = loweringRange(signal, rep, concentricFirst)
        val loweringStartMs = lowering?.first?.let { crossingMs(t, v, it - 1, it, -LOWERING_VELOCITY_MS) ?: t[it] }
        val loweringEndMs = lowering?.last?.let { crossingMs(t, v, it, it + 1, -LOWERING_VELOCITY_MS) ?: t[it] }

        val lead = (SERIES_LEAD_MS / signal.intervalMs).roundToInt()
        val tail = (SERIES_TAIL_MS / signal.intervalMs).roundToInt()
        val seriesStart = max(0, min(lowering?.first ?: liftOff, liftOff) - lead)
        val seriesEnd = min(n - 1, max(lowering?.last ?: concentricEnd, lockoutEnd) + tail)

        fun at(i: Int) = VelocityAtHeight(curve[i], height(i) * 100.0, t[i].toLong())
        return RepMetrics(
            liftOffMs = liftOffMs.toLong(),
            concentricEndMs = concentricEndMs.toLong(),
            romCm = rom * 100.0,
            fullLockoutCm = fullLockout * 100.0,
            meanConcentricVelocityMs = if (concentricSeconds > 0) rom / concentricSeconds else 0.0,
            peakVelocity = at(shownPeak),
            stickingPoint = sticking?.let(::at),
            secondPeak = secondPeak?.let(::at),
            driftMinCm = drift.min() * 100.0,
            driftMaxCm = drift.max() * 100.0,
            eccentricDurationMs = if (loweringStartMs != null && loweringEndMs != null) (loweringEndMs - loweringStartMs).toLong() else null,
            peakEccentricVelocityMs = lowering?.let { r -> r.filter { isMeasured[it] }.ifEmpty { r.toList() }.maxOf { -curve[it] } },
            series = (seriesStart..seriesEnd).map { i ->
                SeriesPoint(t[i].toLong(), height(i), curve[i], signal.xM[i] - x0)
            },
            eccentricStartMs = loweringStartMs?.toLong(),
        )
    }

    /**
     * The rep's way down: after the lift ([concentricFirst], deadlift) or before it (squat/bench). From the last
     * moment near the top to the first moment near the bottom, then out to where the speed passes 0.05 m/s.
     * Null when it's less than half of the rep's own rise, like putting the bar back in the rack.
     */
    internal fun loweringRange(signal: BarSignal, rep: DetectedRep, concentricFirst: Boolean): IntRange? {
        val h = signal.heightM
        val v = signal.velocityMs
        val top = if (concentricFirst) rep.peakIndex else VideoRepDetector.topBefore(h, rep)
        val bottom = if (concentricFirst) rep.nextValleyIndex ?: (top..h.lastIndex).minBy { h[it] } else rep.valleyIndex
        if (h[top] - h[bottom] < VideoRepDetector.LOWERING_FRACTION * (h[rep.peakIndex] - h[rep.valleyIndex])) return null
        // Never higher than the rep's own top: a bar that settles after leaving the rack isn't being lowered yet.
        val topM = min(h[top], h[rep.peakIndex])
        // Never lower than where the lift began: a track that drops at the end of the clip isn't the floor.
        val bottomM = if (concentricFirst) max(h[bottom], rep.floorM) else h[bottom]
        val nearTopM = topM - max(LOWERING_EDGE_M, LOWERING_TOP_FRACTION * (topM - bottomM))
        val nearBottomM = bottomM + LOWERING_EDGE_M
        var start = (top..bottom).lastOrNull { h[it] >= nearTopM } ?: top
        var end = (start..bottom).firstOrNull { h[it] <= nearBottomM } ?: bottom
        while (start > top && v[start - 1] < -LOWERING_VELOCITY_MS) start--
        while (end < bottom && v[end + 1] < -LOWERING_VELOCITY_MS) end++
        return start..end
    }

    /** The time velocity passes [level] between the neighbouring samples [i] and [j] (straight line between them);
     * null when it doesn't pass it there, or one of them is outside the video. */
    internal fun crossingMs(t: DoubleArray, v: DoubleArray, i: Int, j: Int, level: Double): Double? {
        if (i < 0 || j > v.lastIndex || (v[i] < level) == (v[j] < level)) return null
        return t[i] + (level - v[i]) / (v[j] - v[i]) * (t[j] - t[i])
    }

    /**
     * Sticking point = the slowest place between the first velocity peak and [concentricEnd] after which the bar
     * clearly speeds up again ([speedsUpAgain]); the slow end at lockout never is one. The first peak is the first
     * local maximum after lift-off that reaches half the rep's peak velocity (small ripples at lift-off don't count).
     * The place must also be at least 5% of the first peak's velocity below it. Only places of [isMeasured] count.
     */
    internal fun stickingPoint(
        v: DoubleArray, liftOff: Int, concentricEnd: Int, isMeasured: BooleanArray = BooleanArray(v.size) { true }
    ): Int? {
        if (concentricEnd - liftOff < 3) return null
        // The neighbours count too: the curve can have a step at the edge of a gap.
        fun isSeen(i: Int) = isMeasured[i - 1] && isMeasured[i] && isMeasured[i + 1]
        val repPeak = (liftOff..concentricEnd).filter { isMeasured[it] }.maxOfOrNull { v[it] } ?: return null
        val firstPeak = ((liftOff + 1) until concentricEnd).firstOrNull {
            isSeen(it) && v[it] >= v[it - 1] && v[it] > v[it + 1] && v[it] >= FIRST_PEAK_FRACTION * repPeak
        } ?: return null
        return ((firstPeak + 1) until concentricEnd)
            .filter { isSeen(it) && v[it] < v[it - 1] && v[it] <= v[it + 1] }
            .filter { v[firstPeak] - v[it] >= MIN_DIP_FRACTION * v[firstPeak] && speedsUpAgain(v, it, concentricEnd, repPeak, isMeasured) }
            .minByOrNull { v[it] }
    }

    /** After [slow] the bar gets faster by enough, and fast enough, before [concentricEnd]. */
    private fun speedsUpAgain(v: DoubleArray, slow: Int, concentricEnd: Int, repPeak: Double, isMeasured: BooleanArray): Boolean {
        val fastestAfter = ((slow + 1) until concentricEnd).filter { isMeasured[it] }.maxOfOrNull { v[it] } ?: return false
        return fastestAfter - v[slow] >= max(MIN_RISE_MS, MIN_RISE_FRACTION * repPeak) &&
            fastestAfter >= FAST_AGAIN_FRACTION * repPeak
    }
}
