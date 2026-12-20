package com.saiyanstrong.domain.util

import kotlin.math.abs
import kotlin.math.max

/** What "not moving" looks like in this clip: the stationary bar at the start, measured once. */
data class NoiseCalibration(
    /** Last index of the stationary period at the start (-1 = the clip starts moving). */
    val stationaryEndIndex: Int,
    /** Height noise σ over that period (robust: 1.4826 · MAD); 0 when it's too short to measure. */
    val noiseSigmaM: Double,
    /** Height above a rep's floor that counts as lift-off: max(0.5 cm, 4σ). */
    val liftOffThresholdM: Double,
)

/** One rep's concentric, as indices into the [BarSignal]. */
data class DetectedRep(
    val valleyIndex: Int,
    val peakIndex: Int,
    /** Height of the rep's floor: median of the stationary bar around the bottom (or the bottom itself). */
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
    /** A stationary stretch at the bottom shorter than this is a bounce, not a rest. */
    const val MIN_FLOOR_REST_MS = 100.0

    fun detect(signal: BarSignal): RepDetection {
        val calibration = calibrate(signal)
        val h = signal.heightM
        val deadband = max(MIN_DEADBAND_M, 3 * calibration.liftOffThresholdM)
        val pivots = zigzag(h, deadband)
        val ascents = pivots.zipWithNext().withIndex()
            .filter { (_, pair) -> !pair.first.second && pair.second.second }  // valley → peak
        val maxRise = ascents.maxOfOrNull { (_, p) -> h[p.second.first] - h[p.first.first] } ?: 0.0
        val minRise = max(MIN_ROM_M, ROM_FRACTION * maxRise)
        val reps = ascents.filter { (_, p) -> h[p.second.first] - h[p.first.first] >= minRise }
            .map { (pairIndex, pair) ->
                val valley = pair.first.first
                val peak = pair.second.first
                val floor = floorAround(signal, valley)
                val liftOff = (valley..peak).firstOrNull { h[it] - floor > calibration.liftOffThresholdM } ?: peak
                DetectedRep(
                    valleyIndex = valley, peakIndex = peak, floorM = floor, liftOffIndex = liftOff,
                    previousPeakIndex = pivots.getOrNull(pairIndex - 1)?.takeIf { it.second }?.first,
                    nextValleyIndex = pivots.getOrNull(pairIndex + 2)?.takeIf { !it.second }?.first,
                )
            }
        val concentricFirst = pivots.firstOrNull()?.second == false
        return RepDetection(calibration, concentricFirst, reps)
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

    /** Median height of the still run (|v| < 0.05) containing [valley], if it lasts ≥ 100 ms;
     * otherwise the bottom itself (a squat/bench bounce has no rest). */
    private fun floorAround(signal: BarSignal, valley: Int): Double {
        val v = signal.velocityMs
        var a = valley
        var b = valley
        while (a > 0 && abs(v[a - 1]) < STILL_VELOCITY_MS) a--
        while (b < signal.size - 1 && abs(v[b + 1]) < STILL_VELOCITY_MS) b++
        if ((b - a + 1) * signal.intervalMs < MIN_FLOOR_REST_MS) return signal.heightM[valley]
        return median(signal.heightM.copyOfRange(a, b + 1).toList())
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
