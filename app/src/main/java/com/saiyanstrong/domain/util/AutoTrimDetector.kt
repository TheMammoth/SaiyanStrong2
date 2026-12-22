package com.saiyanstrong.domain.util

/** A time range of the video, in microseconds (start inclusive, end inclusive). */
data class TrimRange(val startUs: Long, val endUs: Long) {
    val durationUs: Long get() = endUs - startUs
}

/** Motion energy of one sampled frame: mean absolute difference to the previous sampled frame. */
data class MotionSample(val timestampUs: Long, val energy: Double)

/**
 * Suggests a trim range from a quick motion-energy pass ([MotionSample]s, one per sampled frame).
 *
 * "Big movement" = smoothed energy above `floor + BIG_FRACTION × (peak − floor)`, where floor is the
 * median energy (the still background / small setup movements) and peak the largest smoothed value.
 * The range runs from [PAD_US] before the first big movement to [PAD_US] after the last one, clamped
 * to the video. Returns null when there is no clear movement (peak not well above the floor) — the
 * caller then keeps the whole video.
 */
object AutoTrimDetector {
    const val PAD_US = 1_000_000L
    const val BIG_FRACTION = 0.3
    /** The peak must be at least this many times the floor to count as a real movement. */
    const val MIN_PEAK_TO_FLOOR = 2.0
    const val SMOOTH_WINDOW = 3

    fun suggest(samples: List<MotionSample>, durationUs: Long): TrimRange? {
        if (samples.size < 3 || durationUs <= 0) return null
        val sorted = samples.sortedBy { it.timestampUs }
        val smoothed = smooth(sorted.map { it.energy }, SMOOTH_WINDOW)
        val floor = median(smoothed)
        val peak = smoothed.max()
        if (peak <= 0.0 || peak < floor * MIN_PEAK_TO_FLOOR) return null
        val threshold = floor + BIG_FRACTION * (peak - floor)
        val first = smoothed.indexOfFirst { it >= threshold }
        val last = smoothed.indexOfLast { it >= threshold }
        if (first < 0) return null
        val start = (sorted[first].timestampUs - PAD_US).coerceAtLeast(0L)
        val end = (sorted[last].timestampUs + PAD_US).coerceAtMost(durationUs)
        return if (end > start) TrimRange(start, end) else null
    }

    private fun smooth(values: List<Double>, window: Int): List<Double> {
        val half = window / 2
        return values.indices.map { i ->
            var sum = 0.0
            var n = 0
            for (j in (i - half)..(i + half)) if (j in values.indices) { sum += values[j]; n++ }
            sum / n
        }
    }

    private fun median(values: List<Double>): Double {
        val s = values.sorted()
        val mid = s.size / 2
        return if (s.size % 2 == 1) s[mid] else (s[mid - 1] + s[mid]) / 2.0
    }
}
