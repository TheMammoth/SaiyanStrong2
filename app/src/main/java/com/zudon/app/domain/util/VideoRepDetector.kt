package com.zudon.app.domain.util

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** What "not moving" looks like in this clip: the stationary bar at the start, measured once. */
data class NoiseCalibration(
    /** Last index of the stationary period at the start (-1 = the clip starts moving). */
    val stationaryEndIndex: Int,
    /** Height noise σ over that period (robust: 1.4826 · MAD); 0 when it's too short to measure. */
    val noiseSigmaM: Double,
    /** Noise level that sizes the turn deadband: max(0.5 cm, 4σ). Not used for lift-off. */
    val liftOffThresholdM: Double,
)

/** One rep's concentric, as indices into the [BarSignal]. */
data class DetectedRep(
    val valleyIndex: Int,
    val peakIndex: Int,
    /** Height of the rep's floor: where the bar rested right before lift-off. */
    val floorM: Double,
    val liftOffIndex: Int,
    /** The top before this rep's bottom (null = the clip starts at/below it). */
    val previousPeakIndex: Int?,
    /** The bottom after this rep's top (null = the clip ends before the bar comes back down). */
    val nextValleyIndex: Int?,
)

data class RepDetection(
    val calibration: NoiseCalibration,
    /** True when the lowering comes after each lift (deadlift, overhead press, a clip that starts at the
     * bottom); false when it comes before (squat/bench). See [VideoRepDetector.liftComesFirst]. */
    val concentricFirst: Boolean,
    val reps: List<DetectedRep>,
)

/**
 * Finds reps in a whole-clip [BarSignal] (metres, up positive, SG-smoothed). Calibrates the noise
 * floor from the stationary start, then a hysteresis zigzag finds bottoms/tops (deadband well above
 * the noise so jitter can't create turns) and keeps an ascent as a rep only if it covers ≥ 10 cm
 * and ≥ 50% of the set's biggest ascent (bounces/re-grips don't count). Pure — unit-tested.
 */
object VideoRepDetector {
    const val STILL_VELOCITY_MS = 0.05
    const val MIN_LIFT_OFF_M = 0.005
    const val NOISE_SIGMA_MULTIPLIER = 4.0
    const val MIN_CALIBRATION_MS = 300.0
    const val MIN_DEADBAND_M = 0.03
    const val MIN_ROM_M = 0.10
    const val ROM_FRACTION = 0.5
    /** A way down shorter than this share of the rep's own rise is not its lowering (the rack isn't one). */
    const val LOWERING_FRACTION = 0.5
    /** A rise shorter than this (ms) is a glitch, not a lift. */
    const val MIN_RISE_MS = 400.0
    /** The floor is looked for at most this long before lift-off (ms). */
    const val FLOOR_WINDOW_MS = 500.0

    fun detect(signal: BarSignal): RepDetection {
        val calibration = calibrate(signal)
        val h = signal.heightM
        val deadband = max(MIN_DEADBAND_M, 3 * calibration.liftOffThresholdM)
        val pivots = zigzag(h, deadband)
        // valley → peak, rising for at least 0.4 s (a one-frame tracking glitch is not a lift).
        val ascents = pivots.zipWithNext().withIndex()
            .filter { (_, pair) -> !pair.first.second && pair.second.second }
            .filter { (_, pair) -> riseDurationMs(signal, pair.first.first, pair.second.first) >= MIN_RISE_MS }
        val maxRise = ascents.maxOfOrNull { (_, p) -> h[p.second.first] - h[p.first.first] } ?: 0.0
        val minRise = max(MIN_ROM_M, ROM_FRACTION * maxRise)
        val reps = ascents.filter { (_, p) -> h[p.second.first] - h[p.first.first] >= minRise }
            .map { (pairIndex, pair) ->
                val valley = pair.first.first
                val peak = pair.second.first
                val liftOff = liftOffIndex(signal, valley, peak)
                val floor = floorBefore(signal, liftOff, calibration.liftOffThresholdM)
                DetectedRep(
                    valleyIndex = valley, peakIndex = peak, floorM = floor, liftOffIndex = liftOff,
                    previousPeakIndex = pivots.getOrNull(pairIndex - 1)?.takeIf { it.second }?.first,
                    nextValleyIndex = pivots.getOrNull(pairIndex + 2)?.takeIf { !it.second }?.first,
                )
            }
        if (reps.isNotEmpty()) return RepDetection(calibration, liftComesFirst(h, reps.first()), reps)
        val fallback = largestRise(signal) ?: return RepDetection(calibration, concentricFirst = true, emptyList())
        val (valley, peak) = fallback
        val liftOff = liftOffIndex(signal, valley, peak)
        val rep = DetectedRep(valley, peak, floorBefore(signal, liftOff, calibration.liftOffThresholdM), liftOff, null, null)
        return RepDetection(calibration, liftComesFirst(h, rep), listOf(rep))
    }

    /**
     * False when the bar comes down to the bottom of the set's [first] rep from at least half of that rep's own
     * rise. Not "the first movement in the clip": taking the bar out of the rack goes up too.
     */
    internal fun liftComesFirst(h: DoubleArray, first: DetectedRep): Boolean {
        val wayDown = h[topBefore(h, first)] - h[first.valleyIndex]
        return wayDown < LOWERING_FRACTION * (h[first.peakIndex] - h[first.valleyIndex])
    }

    /** The top the bar comes down from before [rep]'s bottom. */
    internal fun topBefore(h: DoubleArray, rep: DetectedRep): Int =
        rep.previousPeakIndex ?: (0..rep.valleyIndex).maxBy { h[it] }

    /**
     * Fallback when the zigzag finds no rep: the biggest rise (lowest point before → highest point)
     * that climbs more than 50% of the video's whole height range (and at least 3 cm, so noise alone
     * is never a rep) and lasts at least 0.4 s.
     * (valley, peak) indices, or null.
     */
    internal fun largestRise(signal: BarSignal): Pair<Int, Int>? {
        val h = signal.heightM
        if (h.size < 2) return null
        val range = h.max() - h.min()
        if (range <= 0.0) return null
        var lowest = 0
        var best: Pair<Int, Int>? = null
        var bestRise = 0.0
        for (j in 1 until h.size) {
            if (h[j] < h[lowest]) lowest = j
            val rise = h[j] - h[lowest]
            if (rise > max(MIN_DEADBAND_M, ROM_FRACTION * range) && rise > bestRise &&
                riseDurationMs(signal, lowest, j) >= MIN_RISE_MS
            ) {
                bestRise = rise
                best = lowest to j
            }
        }
        return best
    }

    /**
     * How long the bar takes to rise from [valley] to within 5% of [peak]'s height (ms) — a flat top
     * after the rise doesn't count, so a one-frame tracking jump has a near-zero rise time.
     */
    internal fun riseDurationMs(signal: BarSignal, valley: Int, peak: Int): Double {
        val h = signal.heightM
        val target = h[peak] - 0.05 * (h[peak] - h[valley])
        val reached = (valley..peak).firstOrNull { h[it] >= target } ?: peak
        return signal.tMs[reached] - signal.tMs[valley]
    }

    /**
     * Stationary start = the leading run where |velocity| < 0.05 m/s. At least 300 ms of it →
     * σ from its heights and lift-off threshold max(0.5 cm, 4σ); shorter → 0.5 cm.
     */
    fun calibrate(signal: BarSignal): NoiseCalibration {
        val v = signal.velocityMs
        var end = -1
        while (end + 1 < signal.size && abs(v[end + 1]) < STILL_VELOCITY_MS) end++
        if (end < 0 || (end + 1) * signal.intervalMs < MIN_CALIBRATION_MS) {
            return NoiseCalibration(end, 0.0, MIN_LIFT_OFF_M)
        }
        val heights = signal.heightM.copyOfRange(0, end + 1)
        val sigma = 1.4826 * median(heights.map { abs(it - median(heights.toList())) })
        return NoiseCalibration(end, sigma, max(MIN_LIFT_OFF_M, NOISE_SIGMA_MULTIPLIER * sigma))
    }

    /**
     * Lift-off = walk BACKWARDS from the rep's peak velocity to the first sample with v < 0.05 m/s.
     * Velocity only — no height condition: a setup plateau can sit a few cm above the clip's lowest
     * point (22778.mp4: 3–4 cm), and a height gate then never matched, pushing lift-off back to the
     * start of the video. No such sample → the ascent's lowest point.
     */
    internal fun liftOffIndex(signal: BarSignal, valley: Int, peak: Int): Int {
        val v = signal.velocityMs
        val peakVel = (valley..peak).maxBy { v[it] }
        return (peakVel downTo valley).firstOrNull { v[it] < STILL_VELOCITY_MS } ?: valley
    }

    /**
     * Floor = median height of the rest directly before lift-off: the still samples (|v| < 0.05) of the last 0.5 s,
     * going back from lift-off only until the bar was really moving, so faster than that AND more than [movedM] away. What lies
     * before belongs to the rep before: in a fast touch and go the lockout is less than 0.5 s away. A jittery bar that
     * stays in place is still resting. None still → lift-off's own height. All of the rep's heights are measured from it.
     */
    internal fun floorBefore(signal: BarSignal, liftOff: Int, movedM: Double): Double =
        median(floorPlaces(signal, liftOff, movedM).map { signal.heightM[it] })

    /** The places whose heights make the floor, never none. */
    internal fun floorPlaces(signal: BarSignal, liftOff: Int, movedM: Double): List<Int> {
        val h = signal.heightM
        val v = signal.velocityMs
        val window = (FLOOR_WINDOW_MS / signal.intervalMs).roundToInt().coerceAtLeast(1)
        val from = (liftOff - window).coerceAtLeast(0)
        return (liftOff downTo from)
            .takeWhile { abs(v[it]) < STILL_VELOCITY_MS || abs(h[it] - h[liftOff]) <= movedM }
            .filter { abs(v[it]) < STILL_VELOCITY_MS }
            .ifEmpty { listOf(liftOff) }
    }

    /** Alternating bottoms/tops: (index, isPeak). A turn needs to retrace ≥ [deadband]. */
    internal fun zigzag(h: DoubleArray, deadband: Double): List<Pair<Int, Boolean>> {
        val pivots = ArrayList<Pair<Int, Boolean>>()
        if (h.size < 2) return pivots
        var trend = 0
        var hi = 0
        var lo = 0
        var ext = 0
        for (i in 1 until h.size) {
            when (trend) {
                0 -> {
                    if (h[i] > h[hi]) hi = i
                    if (h[i] < h[lo]) lo = i
                    if (h[hi] - h[lo] >= deadband) {
                        if (lo < hi) { pivots += lo to false; trend = 1; ext = hi }
                        else { pivots += hi to true; trend = -1; ext = lo }
                    }
                }
                1 -> if (h[i] >= h[ext]) ext = i
                    else if (h[ext] - h[i] >= deadband) { pivots += ext to true; trend = -1; ext = i }
                else -> if (h[i] <= h[ext]) ext = i
                    else if (h[i] - h[ext] >= deadband) { pivots += ext to false; trend = 1; ext = i }
            }
        }
        if (trend != 0) pivots += ext to (trend == 1)
        return pivots
    }

    internal fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
