package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import kotlin.math.hypot

/**
 * Finds the frames on which the plate's outline sat on something else for a moment and came back
 * (docs/edge_jumps/README.md). [TrackGate] doesn't see them: they are only 2 cm. Pure, unit-tested.
 */
object EdgeJumps {
    /** Further off than this (m) for a moment is a jump. */
    const val JUMP_M = 0.01
    /** So many good frames before and after say what is usual, and at least so many must be there. */
    const val FRAMES_AROUND = 7
    const val MIN_FRAMES_AROUND = 3
    /** Without the template's place: an edge under this share of the scores around it is doubtful … */
    const val DOUBTFUL_BELOW = 0.85
    /** … and the frames it's compared with are at most this far away (ms). */
    const val MAX_AWAY_MS = 200L

    private class Vector(val x: Double, val y: Double) {
        operator fun minus(other: Vector) = Vector(x - other.x, y - other.y)
        operator fun plus(other: Vector) = Vector(x + other.x, y + other.y)
        operator fun times(factor: Double) = Vector(x * factor, y * factor)
        fun dot(other: Vector) = x * other.x + y * other.y
        val length: Double get() = hypot(x, y)
    }

    /** [samples] sorted by time, with these frames LOST ([BarPathSample.interpolated]). Their places stay: [TrackGate] fills them in. */
    fun markLost(samples: List<BarPathSample>, metersPerPixel: Double): List<BarPathSample> {
        val sorted = samples.sortedBy { it.timestampMs }
        if (metersPerPixel <= 0.0) return sorted
        val jumpPx = JUMP_M / metersPerPixel
        val byTemplate = awayFromTemplate(sorted, jumpPx)
        val left = sorted.mapIndexed { i, s -> if (i in byTemplate) s.copy(interpolated = true) else s }
        val alone = awayFromPath(left, jumpPx)
        return left.mapIndexed { i, s -> if (i in alone) s.copy(interpolated = true) else s }
    }

    /**
     * The way from the template's place to the edge's stays the same in a clip. It must differ from the frames before
     * AND from those after: after a new tap it changes for good, and that is no jump.
     */
    private fun awayFromTemplate(samples: List<BarPathSample>, jumpPx: Double): Set<Int> {
        val known = samples.indices.filter { samples[it].let { s -> s.byEdge && !s.interpolated && s.toEdge() != null } }
        val ways = known.map { samples[it].toEdge()!! }
        fun usual(range: IntRange): Vector? = ways.subList(range.first.coerceAtLeast(0), (range.last + 1).coerceAtMost(ways.size))
            .takeIf { it.size >= MIN_FRAMES_AROUND }
            ?.let { near -> Vector(VideoRepDetector.median(near.map { it.x }), VideoRepDetector.median(near.map { it.y })) }
        return known.indices.filter { k ->
            val before = usual(k - FRAMES_AROUND until k)
            val after = usual(k + 1..k + FRAMES_AROUND)
            before != null && after != null && (ways[k] - before).length > jumpPx && (ways[k] - after).length > jumpPx
        }.mapTo(HashSet()) { known[it] }
    }

    /**
     * For frames without a template place: a doubtful edge that is off to the same side of the line between its good
     * neighbours and of where the bar was going before and after. A bar that turns on the floor is below that line
     * but above where it was going, so it stays.
     */
    private fun awayFromPath(samples: List<BarPathSample>, jumpPx: Double): Set<Int> {
        val known = samples.indices.filter { samples[it].let { s -> s.byEdge && !s.interpolated && s.edgeScore != null } }
        val doubtful = known.indices.filter { k ->
            val near = (known.subList((k - FRAMES_AROUND).coerceAtLeast(0), k) +
                known.subList(k + 1, (k + 1 + FRAMES_AROUND).coerceAtMost(known.size))).mapNotNull { samples[it].edgeScore }
            near.size >= MIN_FRAMES_AROUND && samples[known[k]].edgeScore!! < DOUBTFUL_BELOW * VideoRepDetector.median(near)
        }.mapTo(HashSet()) { known[it] }
        val good = known.filter { it !in doubtful }
        return doubtful.filterTo(HashSet()) { i ->
            val s = samples[i]
            if (s.toEdge() != null) return@filterTo false
            val before = good.filter { it < i }.takeLast(2).map { samples[it] }
            val after = good.filter { it > i }.take(2).map { samples[it] }
            val all = before + after
            if (before.size < 2 || after.size < 2 || all.any { kotlin.math.abs(it.timestampMs - s.timestampMs) > MAX_AWAY_MS }) {
                return@filterTo false
            }
            val off = listOf(before[1] to after[0], before[0] to before[1], after[0] to after[1])
                .map { (a, b) -> s.place() - lineAt(a, b, s.timestampMs) }
            off.all { it.length > jumpPx && it.dot(off.first()) > 0 }
        }
    }

    /** Where the straight line through [a] and [b] is at [tMs], also outside them. */
    private fun lineAt(a: BarPathSample, b: BarPathSample, tMs: Long): Vector {
        val span = (b.timestampMs - a.timestampMs).toDouble()
        return if (span <= 0.0) a.place() else a.place() + (b.place() - a.place()) * ((tMs - a.timestampMs) / span)
    }

    private fun BarPathSample.place() = Vector(stableXPx ?: xPx, stableYPx ?: yPx)

    private fun BarPathSample.toEdge(): Vector? {
        val otherX = otherXPx ?: return null
        val otherY = otherYPx ?: return null
        return Vector(xPx - otherX, yPx - otherY)
    }
}
