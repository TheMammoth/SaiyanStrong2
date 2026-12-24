package com.saiyanstrong.util.barpath

import kotlin.math.max
import kotlin.math.min

/**
 * Where the plate's centre is on one frame (frame px), found by its edge, and how clear that edge is (0..1).
 * [lost] = the plate is covered or can't be seen: this is its last place.
 */
data class EdgePoint(val x: Double, val y: Double, val score: Double, val lost: Boolean)

/**
 * Follows a plate by its edge in one direction from a tap (docs/plate_tracking_spec.md, step 2). The size and the
 * angle stay, only the centre moves. When the plate is covered the point waits at its last place, and a circle
 * around it that grows every frame is searched until the edge is back. [sideCovered] = one side of the plate is behind
 * something the whole time (see [OutlineShape]). Pure: [step] asks for the edges it needs.
 */
internal class EdgeFollower(start: PlateOutline, private val sideCovered: Boolean = false) {
    private var last = start
    private var moveX = 0.0
    private var moveY = 0.0
    private val clearScores = ArrayDeque<Double>()
    private var lostFrames = 0

    /** How long the plate hasn't been seen. */
    var lostUs = 0L
        private set

    /** Goes on from ([x],[y]), where the user tapped the plate. */
    fun moveTo(x: Double, y: Double) = goOnFrom(last.copy(x = x, y = y))

    /** The next frame, [intervalUs] after the last one. [edgesAround] gives the edges of a square: centre and half its side. */
    fun step(intervalUs: Long, edgesAround: (x: Double, y: Double, half: Double) -> EdgeMap): EdgePoint {
        val expected = last.copy(x = last.x + moveX, y = last.y + moveY)
        val near = refinePosition(
            edgesAround(expected.x, expected.y, expected.radius + max(ROOM * expected.radius, MIN_ROOM_PX)), expected, sideCovered, fine = true,
        )
        val usual = if (clearScores.size > FRAMES_FOR_USUAL) median(clearScores) else near.score
        if (near.score >= max(COVERED_BELOW * usual, PlateFinder.MIN_SCORE)) {
            val beforeX = last.x
            val beforeY = last.y
            goOnFrom(near.outline)
            moveX = (near.outline.x - beforeX) / 2
            moveY = (near.outline.y - beforeY) / 2
            return seen(near)
        }

        lostFrames++
        val reach = min(FIRST_REACH_PX + REACH_PER_FRAME_PX * lostFrames, MAX_REACH * last.radius)
        val around = findNear(
            edgesAround(last.x, last.y, last.radius + reach + MIN_ROOM_PX), last, reach,
            step = max(MIN_GRID_STEP_PX, reach / 6), within = reach, sideCovered = sideCovered, fine = true,
        )
        if (around.score >= max(BACK_ABOVE * usual, PlateFinder.MIN_SCORE)) {
            goOnFrom(around.outline)
            return seen(around)
        }
        moveX = 0.0
        moveY = 0.0
        lostUs += intervalUs
        return EdgePoint(last.x, last.y, near.score, lost = true)
    }

    private fun goOnFrom(outline: PlateOutline) {
        last = outline
        moveX = 0.0
        moveY = 0.0
        lostFrames = 0
        lostUs = 0L
    }

    private fun seen(found: ScoredOutline): EdgePoint {
        clearScores += found.score
        if (clearScores.size > USUAL_FRAMES) clearScores.removeFirst()
        return EdgePoint(found.outline.x, found.outline.y, found.score, lost = false)
    }

    private companion object {
        /** Covered = under this share of the usual score, back = above the other one. */
        const val COVERED_BELOW = 0.7
        const val BACK_ABOVE = 0.8
        /** The usual score is the median of the last good frames, once there are a few. */
        const val USUAL_FRAMES = 60
        const val FRAMES_FOR_USUAL = 5
        /** The searched circle around a covered plate: px, and at most this share of the plate's radius. */
        const val FIRST_REACH_PX = 12.0
        const val REACH_PER_FRAME_PX = 4.0
        const val MAX_REACH = 0.8
        const val MIN_GRID_STEP_PX = 5.0
        /** Room around the outline in the square that is read, as a share of the radius and at least in px. */
        const val ROOM = 0.3
        const val MIN_ROOM_PX = 40.0
    }
}

internal fun median(values: Collection<Double>): Double {
    val sorted = values.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}
