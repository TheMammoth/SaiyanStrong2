package com.saiyanstrong.domain.util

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
    /** Height of the rep's floor: median height in the 0.5 s before lift-off. */
    val floorM: Double,
    val liftOffIndex: Int,
    /** The top before this rep's bottom (null = the clip starts at/below it). */
    val previousPeakIndex: Int?,
    /** The bottom after this rep's top (null = the clip ends before the bar comes back down). */
    val nextValleyIndex: Int?,
)

data class RepDetection(
    val calibration: NoiseCalibration,
    /** True when the bar first moves UP (deadlift: lowering comes after each lift); false when it
     * first moves DOWN (squat/bench: lowering comes before each lift). */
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
    /** A rise shorter than this (ms) is a glitch, not a lift. */
    const val MIN_RISE_MS = 400.0
    /** Lift-off must be within this height of the ascent's lowest point (m). */
    const val NEAR_FLOOR_M = 0.03
    /** The floor is the median height over this long before lift-off (ms). */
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
                val floor = floorBefore(signal, liftOff, valley)
                DetectedRep(
                    valleyIndex = valley, peakIndex = peak, floorM = floor, liftOffIndex = liftOff,
                    previousPeakIndex = pivots.getOrNull(pairIndex - 1)?.takeIf { it.second }?.first,
                    nextValleyIndex = pivots.getOrNull(pairIndex + 2)?.takeIf { !it.second }?.first,
                )
            }
        val concentricFirst = pivots.firstOrNull()?.second == false
        if (reps.isNotEmpty()) return RepDetection(calibration, concentricFirst, reps)
        val fallback = largestRise(signal) ?: return RepDetection(calibration, concentricFirst, emptyList())
        val (valley, peak) = fallback
        val liftOff = liftOffIndex(signal, valley, peak)
        val rep = DetectedRep(valley, peak, floorBefore(signal, liftOff, valley), liftOff, null, null)
        return RepDetection(calibration, concentricFirst, listOf(rep))
    }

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
     * Lift-off = walk BACKWARDS from the rep's peak velocity to the last sample that is still
     * (v < 0.05 m/s) and near the bottom (< 3 cm above the ascent's lowest point). Working back from
     * the lift means a long setup — wiggles, re-grips, pulling the slack out — can't be taken for the
     * start of the rep. No such sample → the ascent's lowest point.
     */
    internal fun liftOffIndex(signal: BarSignal, valley: Int, peak: Int): Int {
        val h = signal.heightM
        val v = signal.velocityMs
        val peakVel = (valley..peak).maxBy { v[it] }
        val bottom = h[valley]
        return (peakVel downTo valley).firstOrNull { v[it] < STILL_VELOCITY_MS && h[it] - bottom < NEAR_FLOOR_M } ?: valley
    }

    /**
     * Floor = median height in the 0.5 s before lift-off, over the samples there that are at rest on
     * the bottom (still, and within 3 cm of the ascent's lowest point). For a bar resting on the floor
     * (deadlift) that is the whole window; a squat/bench bounce has no rest, and its descent samples
     * would otherwise lift the floor and shorten the ROM. None qualify → lift-off's own height.
     */
    internal fun floorBefore(signal: BarSignal, liftOff: Int, valley: Int): Double {
        val h = signal.heightM
        val v = signal.velocityMs
        val window = (FLOOR_WINDOW_MS / signal.intervalMs).roundToInt().coerceAtLeast(1)
        val from = (liftOff - window).coerceAtLeast(0)
        val resting = (from..liftOff).filter { abs(v[it]) < STILL_VELOCITY_MS && h[it] - h[valley] < NEAR_FLOOR_M }
        return if (resting.isEmpty()) h[liftOff] else median(resting.map { h[it] })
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
