package com.zudon.app.util.barpath

import kotlin.math.abs
import org.opencv.core.Mat

/**
 * The plate's edge in the frames of one clip: an [EdgeFollower] for each direction from the first tap. Runs in the
 * frame loop of [trackHub], next to the template match, and reads only a square around the plate from every frame.
 * [plate] = the outline found at the tap, frame px.
 */
internal class PlateEdgeTracker(private var plate: PlateOutline) {
    private var light: PictureLight? = null
    private var lightAtUs = 0L
    /** On the tapped frame one side of the plate was behind something. */
    private var sideCovered = false
    private var frames = 0
    private var clearFrames = 0

    /**
     * The edge is clear enough to go by: its median score is [CLEAR_SCORE] or more. If it isn't at the end, the whole
     * clip uses the template match. Frames are added with [count].
     */
    val leads: Boolean get() = 2 * clearFrames >= frames

    /** The tapped frame: the outline is put exactly on the edge first. */
    fun start(gray: Mat, timestampUs: Long): EdgePoint {
        val edges = edges(gray, timestampUs, plate.x, plate.y, 1.5 * plate.radius)
        var found = findNear(edges, plate, reach = START_REACH_PX, step = START_REACH_PX / 2, fine = true)
        val shape = OutlineShape(found.outline)
        sideCovered = shape.quarters(shape.edgePerPoint(edges, found.outline.x, found.outline.y)).oneSideCovered
        if (sideCovered) found = refineOutline(edges, found.outline, sideCovered = true)
        val lost = found.score < PlateFinder.MIN_SCORE
        if (!lost) plate = found.outline
        return EdgePoint(plate.x, plate.y, found.score, lost).also { count(it, templateSeesPlate = true) }
    }

    /** When the template doesn't see the plate either, it's covered: that says nothing about how clear its edge is. */
    fun count(point: EdgePoint, templateSeesPlate: Boolean) {
        if (point.lost && !templateSeesPlate) return
        frames++
        if (point.score >= CLEAR_SCORE) clearFrames++
    }

    fun newPass() = Pass()

    /** One direction from the tapped frame. */
    inner class Pass {
        private val follower = EdgeFollower(plate, sideCovered)

        /** Not seen for so long that the user has to tap the plate again. Somebody who walks past is gone sooner. */
        val isLost: Boolean get() = follower.lostUs >= MAX_LOST_US

        fun moveTo(x: Double, y: Double) = follower.moveTo(x, y)

        /** [template] = where the template match has the plate on this frame, null when it doesn't see it. */
        fun step(gray: Mat, timestampUs: Long, intervalUs: Long, template: Pair<Double, Double>?): EdgePoint =
            follower.step(intervalUs, template) { x, y, half -> edges(gray, timestampUs, x, y, half) }
    }

    /** The light hardly changes from frame to frame, and measuring it takes the whole picture. */
    private fun edges(gray: Mat, timestampUs: Long, x: Double, y: Double, half: Double): EdgeMap {
        val known = light?.takeIf { abs(timestampUs - lightAtUs) < LIGHT_EVERY_US }
        val now = known ?: pictureLight(gray).also {
            light = it
            lightAtUs = timestampUs
        }
        return edgesAround(gray, now, x, y, half)
    }

    companion object {
        const val CLEAR_SCORE = 0.5
        const val MAX_LOST_US = 1_500_000L
        private const val LIGHT_EVERY_US = 1_000_000L
        private const val START_REACH_PX = 8.0
    }
}
