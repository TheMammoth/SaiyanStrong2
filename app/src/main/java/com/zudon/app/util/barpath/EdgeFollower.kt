package com.zudon.app.util.barpath

import kotlin.math.hypot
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
 *
 * A doubtful edge gets a second look ([secondLook]): the outline may have slipped onto something else for a frame
 * (docs/edge_jumps/README.md). A frame that stays doubtful is lost, and the next one is expected where the plate was going.
 */
internal class EdgeFollower(start: PlateOutline, private val sideCovered: Boolean = false) {
    private var last = start
    /** How far the plate moves per frame, px. */
    private var speedX = 0.0
    private var speedY = 0.0
    private val clearScores = ArrayDeque<Double>()
    /** The way from the template's place to the edge's on the last clear frames: the two don't follow the same point. */
    private val fromTemplate = ArrayDeque<Pair<Double, Double>>()
    private var lostFrames = 0

    /** How long the plate hasn't been seen. */
    var lostUs = 0L
        private set

    /** Goes on from ([x],[y]), where the user tapped the plate. */
    fun moveTo(x: Double, y: Double) {
        // The template is cut again there, around another point.
        fromTemplate.clear()
        goOnFrom(last.copy(x = x, y = y))
    }

    /**
     * The next frame, [intervalUs] after the last one. [template] = where the template match has the plate, null when it
     * doesn't see it. [edgesAround] gives the edges of a square: centre and half its side.
     */
    fun step(
        intervalUs: Long, template: Pair<Double, Double>? = null, edgesAround: (x: Double, y: Double, half: Double) -> EdgeMap,
    ): EdgePoint {
        val expected = last.copy(x = last.x + speedX * (lostFrames + 0.5), y = last.y + speedY * (lostFrames + 0.5))
        val room = max(ROOM * expected.radius, MIN_ROOM_PX)
        val edges = edgesAround(expected.x, expected.y, expected.radius + room)
        val near = refinePosition(edges, expected, sideCovered, fine = true)
        val usual = if (clearScores.size > FRAMES_FOR_USUAL) median(clearScores) else near.score
        val byTemplate = placeByTemplate(template)
        val isClear = near.score >= max(DOUBTFUL_BELOW * usual, PlateFinder.MIN_SCORE)
        val found = if (isClear) near else secondLook(near, expected, room, edges, usual, byTemplate, edgesAround)
        if (found != null) {
            val frames = lostFrames + 1
            val newSpeedX = (found.outline.x - last.x) / frames
            val newSpeedY = (found.outline.y - last.y) / frames
            goOnFrom(found.outline)
            speedX = newSpeedX
            speedY = newSpeedY
            return seen(found, usual, template)
        }

        lostFrames++
        val reach = min(FIRST_REACH_PX + REACH_PER_FRAME_PX * lostFrames, MAX_REACH * last.radius)
        val around = findNear(
            edgesAround(last.x, last.y, last.radius + reach + MIN_ROOM_PX), last, reach,
            step = max(MIN_GRID_STEP_PX, reach / 6), within = reach, sideCovered = sideCovered, fine = true,
        )
        val isInPlace = when {
            around.score >= DOUBTFUL_BELOW * usual -> true
            byTemplate != null -> around.outline.isAt(byTemplate)
            else -> lostFrames > GOES_ON_FRAMES || isOnTheWay(around.outline, lostFrames)
        }
        val isBack = isInPlace && around.score >= max(BACK_ABOVE * usual, PlateFinder.MIN_SCORE)
        if (isBack) {
            goOnFrom(around.outline)
            return seen(around, usual, template)
        }
        if (lostFrames >= GOES_ON_FRAMES) {
            speedX = 0.0
            speedY = 0.0
        }
        lostUs += intervalUs
        return EdgePoint(last.x, last.y, near.score, lost = true)
    }

    /**
     * The best of three places: [near], the best one in the whole square around [expected], and the one at the template's
     * place. It has to be where the template has the plate. Without a template: where the plate was going, else a clear
     * edge anywhere. Null = none is good.
     */
    private fun secondLook(
        near: ScoredOutline, expected: PlateOutline, room: Double, edges: EdgeMap, usual: Double,
        byTemplate: Pair<Double, Double>?, edgesAround: (x: Double, y: Double, half: Double) -> EdgeMap,
    ): ScoredOutline? {
        val wide = findNear(
            edges, expected, reach = room, step = max(MIN_GRID_STEP_PX, room / 6), within = room, sideCovered = sideCovered, fine = true,
        )
        val atTemplate = byTemplate?.let { (x, y) ->
            refinePosition(
                edgesAround(x, y, last.radius + MIN_ROOM_PX), last.copy(x = x, y = y), sideCovered, fine = true, within = tolerance,
            )
        }
        val good = listOfNotNull(near, wide, atTemplate)
            .filter { it.score >= max(COVERED_BELOW * usual, PlateFinder.MIN_SCORE) }
            .sortedByDescending { it.score }
        if (byTemplate != null) return good.firstOrNull { it.outline.isAt(byTemplate) }
        return good.firstOrNull { isOnTheWay(it.outline, lostFrames + 1) } ?: good.firstOrNull { it.score >= DOUBTFUL_BELOW * usual }
    }

    /** Where the edge should be when the template is right. Null = the template doesn't see the plate, or it's too early to tell. */
    private fun placeByTemplate(template: Pair<Double, Double>?): Pair<Double, Double>? {
        if (template == null || fromTemplate.size <= FRAMES_FOR_USUAL) return null
        return template.first + median(fromTemplate.map { it.first }) to template.second + median(fromTemplate.map { it.second })
    }

    /** About 1 cm on a 45 cm plate. */
    private val tolerance: Double get() = max(TOLERANCE * last.radius, MIN_TOLERANCE_PX)

    private fun PlateOutline.isAt(place: Pair<Double, Double>) = hypot(x - place.first, y - place.second) <= tolerance

    /** Between the last place and where the plate is [frames] later if it kept its speed. */
    private fun isOnTheWay(outline: PlateOutline, frames: Int): Boolean {
        val wayX = speedX * frames
        val wayY = speedY * frames
        val length = wayX * wayX + wayY * wayY
        val x = outline.x - last.x
        val y = outline.y - last.y
        val share = if (length > 0) ((x * wayX + y * wayY) / length).coerceIn(0.0, 1.0) else 0.0
        return hypot(x - share * wayX, y - share * wayY) <= tolerance
    }

    private fun goOnFrom(outline: PlateOutline) {
        last = outline
        speedX = 0.0
        speedY = 0.0
        lostFrames = 0
        lostUs = 0L
    }

    private fun seen(found: ScoredOutline, usual: Double, template: Pair<Double, Double>?): EdgePoint {
        clearScores += found.score
        if (clearScores.size > USUAL_FRAMES) clearScores.removeFirst()
        if (template != null && found.score >= DOUBTFUL_BELOW * usual) {
            fromTemplate += found.outline.x - template.first to found.outline.y - template.second
            if (fromTemplate.size > USUAL_FRAMES) fromTemplate.removeFirst()
        }
        return EdgePoint(found.outline.x, found.outline.y, found.score, lost = false)
    }

    private companion object {
        /** Under this share of the usual score an edge gets a second look. */
        const val DOUBTFUL_BELOW = 0.85
        /** Covered = under this share of the usual score, back = above the other one. */
        const val COVERED_BELOW = 0.7
        const val BACK_ABOVE = 0.8
        /** The usual score is the median of the last good frames, once there are a few. */
        const val USUAL_FRAMES = 60
        const val FRAMES_FOR_USUAL = 5
        /** So many lost frames long the plate is expected to go on as before, then to stand still. */
        const val GOES_ON_FRAMES = 3
        /** Two places are the same when they are this close: a share of the radius, and at least px. */
        const val TOLERANCE = 0.05
        const val MIN_TOLERANCE_PX = 3.0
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
