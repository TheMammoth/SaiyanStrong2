package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BarPathSample
import kotlin.math.hypot

/**
 * Rejects impossible jumps in a tracked path before any smoothing, so one bad frame can never
 * become a velocity peak or a fake rep. Pure — unit-tested.
 */
object TrackGate {
    /** No barbell moves faster than this (m/s); a faster jump from the last good point is a tracking glitch. */
    const val MAX_SPEED_MS = 3.0

    /**
     * Walks outwards from the anchor — the most confident sample, i.e. the tapped reference frame — in
     * both directions. A sample that moved more than [maxSpeedMs] (camera-compensated position,
     * [metersPerPixel]) since the LAST GOOD sample is marked LOST ([BarPathSample.interpolated]), so
     * a glitch that stays put for several frames is rejected until the track comes back. Already-LOST
     * samples stay LOST. Every LOST sample then gets its raw and stable positions linearly interpolated
     * between good neighbours (ends clamped). Returns the samples sorted by time.
     */
    fun rejectJumps(samples: List<BarPathSample>, metersPerPixel: Double, maxSpeedMs: Double = MAX_SPEED_MS): List<BarPathSample> {
        if (samples.size < 2 || metersPerPixel <= 0.0) return samples.sortedBy { it.timestampMs }
        val sorted = samples.sortedBy { it.timestampMs }
        val lost = BooleanArray(sorted.size) { sorted[it].interpolated }
        val anchor = sorted.indices.filter { !lost[it] }.maxByOrNull { sorted[it].confidence ?: 0.0 }
            ?: return sorted
        fun x(s: BarPathSample) = s.stableXPx ?: s.xPx
        fun y(s: BarPathSample) = s.stableYPx ?: s.yPx
        fun walk(indices: IntProgression) {
            var good = anchor
            for (i in indices) {
                if (lost[i]) continue
                val a = sorted[good]
                val b = sorted[i]
                val dtS = kotlin.math.abs(b.timestampMs - a.timestampMs) / 1000.0
                val distM = hypot(x(b) - x(a), y(b) - y(a)) * metersPerPixel
                if (dtS <= 0.0 || distM / dtS > maxSpeedMs) lost[i] = true else good = i
            }
        }
        walk((anchor + 1) until sorted.size)
        walk((anchor - 1) downTo 0)
        if (lost.none { it } ) return sorted

        val good = sorted.indices.filter { !lost[it] }
        fun lerp(i: Int, value: (BarPathSample) -> Double?): Double? {
            val before = good.lastOrNull { it < i }
            val after = good.firstOrNull { it > i }
            val va = before?.let { value(sorted[it]) }
            val vb = after?.let { value(sorted[it]) }
            return when {
                va != null && vb != null -> {
                    val ta = sorted[before].timestampMs.toDouble()
                    val tb = sorted[after].timestampMs.toDouble()
                    val f = if (tb > ta) (sorted[i].timestampMs - ta) / (tb - ta) else 0.0
                    va + (vb - va) * f
                }
                else -> va ?: vb
            }
        }
        return sorted.mapIndexed { i, s ->
            if (!lost[i] || good.isEmpty()) s
            else s.copy(
                xPx = lerp(i) { it.xPx } ?: s.xPx,
                yPx = lerp(i) { it.yPx } ?: s.yPx,
                stableXPx = if (s.stableXPx != null) lerp(i) { it.stableXPx } else null,
                stableYPx = if (s.stableYPx != null) lerp(i) { it.stableYPx } else null,
                interpolated = true,
            )
        }
    }
}
