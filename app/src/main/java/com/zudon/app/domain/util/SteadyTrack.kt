package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import kotlin.math.hypot
import kotlin.math.min

/**
 * Takes the shake of the measurement out of a track (docs/shaky_correction/README.md) and writes the result beside the raw
 * places ([BarPathSample.steadyXPx], [BarPathSample.steadyStableXPx]), never over them: it can be worked out again at any
 * time, also for a saved track. Comes after [EdgeJumps] and [TrackGate]. Pure, unit-tested.
 *
 *  1. The plate's edge is right but shakes, the template is steady but drifts: the place is the template's place plus the
 *     smoothed way from the template to the edge. Only in a clip that goes by the edge.
 *  2. The camera correction of every frame is a bit wrong by chance: at the bar's place it's smoothed over time, except
 *     where the phone really made a jolt ([PhoneJolts]).
 */
object SteadyTrack {
    /** Another point after a new tap, in a track that doesn't say which template it was: the way to the edge changes by this much (m) … */
    const val NEW_POINT_M = 0.005
    /** … and by this many times what it differs among the frames before and after. Real clips without a new tap reach 3.8. */
    const val NEW_POINT_TIMES = 5.0
    private const val FRAMES_AROUND = 7
    private const val MIN_FRAMES_AROUND = 5
    /** Where the template is lost, the place goes over to the edge's in this time (ms). */
    const val CHANGE_OVER_MS = 400.0

    /** A row of values for x and one for y. */
    private class Way(val x: DoubleArray, val y: DoubleArray) {
        inline fun map(change: (DoubleArray) -> DoubleArray) = Way(change(x), change(y))
    }

    /** [samples] sorted by time. */
    fun of(samples: List<BarPathSample>, metersPerPixel: Double): List<BarPathSample> {
        val raw = samples.map { it.copy(steadyXPx = null, steadyYPx = null, steadyStableXPx = null, steadyStableYPx = null) }
        val t = DoubleArray(raw.size) { raw[it].timestampMs.toDouble() }
        val interval = BarSignalBuilder.medianInterval(t)
        if (raw.size < TimeSmoother.MIN_FRAMES || interval <= 0.0 || metersPerPixel <= 0.0) return raw
        val place = place(raw, t, interval, metersPerPixel)
        val camera = camera(raw, place, t, interval, metersPerPixel)
        return raw.mapIndexed { i, s ->
            s.copy(
                steadyXPx = place.x[i], steadyYPx = place.y[i],
                steadyStableXPx = camera?.let { place.x[i] + it.x[i] }, steadyStableYPx = camera?.let { place.y[i] + it.y[i] }
            )
        }
    }

    /** Where the bar is in the picture. */
    private fun place(samples: List<BarPathSample>, t: DoubleArray, interval: Double, metersPerPixel: Double): Way {
        val edge = Way(DoubleArray(t.size) { samples[it].xPx }, DoubleArray(t.size) { samples[it].yPx })
        val hasBoth = BooleanArray(t.size) { i -> samples[i].let { it.byEdge && !it.interpolated && it.otherXPx != null && it.otherYPx != null } }
        val both = t.indices.filter { hasBoth[it] }
        if (both.size < TimeSmoother.MIN_FRAMES) return edge
        // From the template to the edge.
        val way = Way(
            DoubleArray(t.size) { if (hasBoth[it]) edge.x[it] - samples[it].otherXPx!! else 0.0 },
            DoubleArray(t.size) { if (hasBoth[it]) edge.y[it] - samples[it].otherYPx!! else 0.0 }
        )
        val starts = newPoints(samples, both, way, metersPerPixel)
        // How far the steady place is from the edge's.
        val move = Way(DoubleArray(t.size), DoubleArray(t.size))
        val known = BooleanArray(t.size)
        (listOf(0) + starts + t.size).zipWithNext { from, to ->
            val part = from until to
            if (part.count { hasBoth[it] } < TimeSmoother.MIN_FRAMES) return@zipWithNext
            val smooth = way.map { smoothPart(t, it, hasBoth, part, interval) }
            for (i in part) if (hasBoth[i]) {
                move.x[i] = smooth.x[i - from] - way.x[i]
                move.y[i] = smooth.y[i - from] - way.y[i]
                known[i] = true
            }
        }
        changeOver(t, known, move.x)
        changeOver(t, known, move.y)
        return Way(DoubleArray(t.size) { edge.x[it] + move.x[it] }, DoubleArray(t.size) { edge.y[it] + move.y[it] })
    }

    /** The frames from which on the template follows another point: told by the track, or seen in an older one. */
    private fun newPoints(samples: List<BarPathSample>, both: List<Int>, way: Way, metersPerPixel: Double): List<Int> {
        if (samples.none { it.templateNumber == null }) {
            return (1 until samples.size).filter { samples[it].templateNumber != samples[it - 1].templateNumber }
        }
        fun middle(places: List<Int>, values: DoubleArray) = VideoRepDetector.median(places.map { values[it] })
        return (MIN_FRAMES_AROUND..both.size - MIN_FRAMES_AROUND).filter { k ->
            val sides = listOf(both.subList((k - FRAMES_AROUND).coerceAtLeast(0), k), both.subList(k, (k + FRAMES_AROUND).coerceAtMost(both.size)))
            val middles = sides.map { middle(it, way.x) to middle(it, way.y) }
            val step = hypot(middles[1].first - middles[0].first, middles[1].second - middles[0].second)
            val spread = sides.zip(middles).maxOf { (side, at) -> side.maxOf { hypot(way.x[it] - at.first, way.y[it] - at.second) } }
            step * metersPerPixel > NEW_POINT_M && step > NEW_POINT_TIMES * spread
        }.map { both[it] }
    }

    /** Without the template the edge counts; what the place was away from it at the last frame with both is taken back little by little. */
    private fun changeOver(t: DoubleArray, known: BooleanArray, move: DoubleArray) {
        var before: Int? = null
        var i = 0
        while (i < t.size) {
            if (known[i]) {
                before = i++
                continue
            }
            val after = (i until t.size).firstOrNull { known[it] }
            val from = before
            val time = if (from != null && after != null) min(CHANGE_OVER_MS, t[after] - t[from]) else CHANGE_OVER_MS
            for (k in i until (after ?: t.size)) {
                val rest = if (from == null) 0.0 else move[from] * (1 - (t[k] - t[from]) / time).coerceAtLeast(0.0)
                val next = if (after == null) 0.0 else move[after] * (1 - (t[after] - t[k]) / time).coerceAtLeast(0.0)
                move[k] = rest + next
            }
            i = after ?: t.size
        }
    }

    /** What has to be added to [place] to take the phone's movement out. Null = this track has no camera correction. */
    private fun camera(samples: List<BarPathSample>, place: Way, t: DoubleArray, interval: Double, metersPerPixel: Double): Way? {
        if (samples.any { it.stableXPx == null || it.stableYPx == null }) return null
        val raw = Way(
            DoubleArray(t.size) { samples[it].stableXPx!! - samples[it].xPx }, DoubleArray(t.size) { samples[it].stableYPx!! - samples[it].yPx }
        )
        // A rejected frame only carries the correction of an earlier one.
        val isMeasured = BooleanArray(t.size) { i -> samples[i].let { !it.interpolated && it.homographyAccepted != false && !it.lowStability } }
        if (isMeasured.count { it } < TimeSmoother.MIN_FRAMES) return raw
        val measured = raw.map { TimeSmoother.filled(t, it, isMeasured) }
        val smooth = raw.map { TimeSmoother.smooth(t, it, isMeasured, interval) }
        val inX = PhoneJolts.find(t, place.x, measured.x, smooth.x, interval, metersPerPixel)
        val inY = PhoneJolts.find(t, place.y, measured.y, smooth.y, interval, metersPerPixel)
        val isJolt = BooleanArray(t.size) { inX[it] || inY[it] }
        if (isJolt.none { it }) return smooth
        // The measured correction inside a jolt; what lies before and after it is smoothed on its own.
        val result = measured.map { it.copyOf() }
        var from = 0
        while (from < t.size) {
            val to = (from until t.size).firstOrNull { isJolt[it] != isJolt[from] } ?: t.size
            val part = from until to
            if (!isJolt[from] && part.count { isMeasured[it] } >= TimeSmoother.MIN_FRAMES) {
                smoothPart(t, raw.x, isMeasured, part, interval).copyInto(result.x, from)
                smoothPart(t, raw.y, isMeasured, part, interval).copyInto(result.y, from)
            }
            from = to
        }
        return result
    }

    private fun smoothPart(t: DoubleArray, values: DoubleArray, isValid: BooleanArray, part: IntRange, interval: Double): DoubleArray =
        TimeSmoother.smooth(t.sliceArray(part), values.sliceArray(part), isValid.sliceArray(part), interval)
}
