package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import kotlin.math.hypot

/**
 * Where the numbers box is, as a share of the room it can move in: 0 = left or top, 1 = right or bottom. So it's the
 * same spot on the screen and in the saved video, whatever their sizes are.
 */
data class NumbersPlace(val across: Float, val down: Float) {
    companion object {
        val TOP_LEFT = NumbersPlace(0f, 0f)
        val TOP_RIGHT = NumbersPlace(1f, 0f)
        val BOTTOM_LEFT = NumbersPlace(0f, 1f)
        val BOTTOM_RIGHT = NumbersPlace(1f, 1f)
    }
}

/** The place the user gave the numbers. It counts only for the video at [videoPath]. */
data class MovedNumbers(val videoPath: String, val place: NumbersPlace)

/** The [room] (under the label, inside the picture) and the size of the box or the strip in it, all in px. [unit] = 1/390 of its text's scale. */
internal data class NumbersLayout(val room: FittedRect, val width: Float, val height: Float, val unit: Float, val isStrip: Boolean) {
    private val freeWidth = (room.width - width).coerceAtLeast(0f)
    private val freeHeight = (room.height - height).coerceAtLeast(0f)

    fun boxAt(place: NumbersPlace) =
        FittedRect(room.left + place.across.coerceIn(0f, 1f) * freeWidth, room.top + place.down.coerceIn(0f, 1f) * freeHeight, width, height)

    /** The place nearest to a box with this corner, so it never leaves the room. */
    fun placeAt(left: Float, top: Float) = NumbersPlace(share(left - room.left, freeWidth), share(top - room.top, freeHeight))

    /** Where the box stays when the finger lets go: the strip only at the top or the bottom. */
    fun dropped(place: NumbersPlace) = if (isStrip) NumbersPlace(0f, if (place.down < 0.5f) 0f else 1f) else place

    private fun share(distance: Float, free: Float) = if (free <= 0f) 0f else (distance / free).coerceIn(0f, 1f)
}

/** At least [smallest] wide and high, with the same middle: small boxes are easier to touch. */
internal fun FittedRect.grownTo(smallest: Float): FittedRect {
    val newWidth = maxOf(width, smallest)
    val newHeight = maxOf(height, smallest)
    return FittedRect(left - (newWidth - width) / 2, top - (newHeight - height) / 2, newWidth, newHeight)
}

internal fun FittedRect.contains(x: Float, y: Float) = x in left..left + width && y in top..top + height

/** What TalkBack offers on the numbers; null = back to the automatic place. */
internal fun numbersActions(isStrip: Boolean): List<Pair<String, NumbersPlace?>> {
    val places: List<Pair<String, NumbersPlace?>> = if (isStrip) listOf(
        "Move numbers to the top" to NumbersPlace.TOP_LEFT, "Move numbers to the bottom" to NumbersPlace.BOTTOM_LEFT
    ) else listOf(
        "Move numbers to the top left" to NumbersPlace.TOP_LEFT, "Move numbers to the top right" to NumbersPlace.TOP_RIGHT,
        "Move numbers to the bottom left" to NumbersPlace.BOTTOM_LEFT, "Move numbers to the bottom right" to NumbersPlace.BOTTOM_RIGHT
    )
    return places + Pair("Back to the automatic place", null)
}

/** Something the numbers shouldn't cover: a round spot of the video (px). */
internal class Spot(val x: Double, val y: Double, val radius: Double)

/** Half the drawn line with a little room, in 1/390 of the picture's width. */
private const val LINE_RADIUS = 5f

/** Room around the path when there is no plate, in the same unit. */
private const val NO_PLATE_RADIUS = 20f

/** With a moving phone the whole path moves in the picture. This many frames and points are enough to see where it goes. */
private const val LINE_FRAMES = 24
private const val LINE_POINTS = 150

/**
 * The bar with its plate ([plateRadiusPx]; null = no plate) on every frame of the reps, and the drawn path, also where a
 * moving phone brings it later.
 */
internal fun videoSpots(
    samples: List<BarPathSample>, reps: List<RepMetrics>, videoWidthPx: Int, videoHeightPx: Int, plateRadiusPx: Double?
): List<Spot> {
    val unit = videoWidthPx / OverlayPainter.DESIGN_WIDTH.toDouble()
    val barRadius = maxOf(plateRadiusPx ?: (NO_PLATE_RADIUS * unit), LINE_RADIUS * unit)
    fun spot(x: Double, y: Double, radius: Double) =
        Spot(x, y, radius).takeIf { x in 0.0..videoWidthPx.toDouble() && y in 0.0..videoHeightPx.toDouble() }

    val sorted = samples.sortedBy { it.timestampMs }
    val path = sorted.filter { !it.interpolated && phaseAt(it.timestampMs, reps) != null }
    val bar = path.mapNotNull { spot(it.xPx, it.yPx, barRadius) }
    val points = path.filter { it.stableXPx != null && it.stableYPx != null }.thinnedTo(LINE_POINTS)
    if (points.isEmpty()) return bar
    val frames = sorted.filter { it.homography != null && it.timestampMs >= points.first().timestampMs }.thinnedTo(LINE_FRAMES)
    return bar + frames.flatMap { frame ->
        val inverse = frame.homography?.let(::invertHomography) ?: return@flatMap emptyList<Spot>()
        points.filter { it.timestampMs <= frame.timestampMs }.mapNotNull { point ->
            val (x, y) = applyHomography(inverse, point.stableXPx ?: point.xPx, point.stableYPx ?: point.yPx)
            spot(x, y, LINE_RADIUS * unit)
        }
    }
}

/** At most [count] of them, evenly spread, with the first and the last. */
private fun <T> List<T>.thinnedTo(count: Int): List<T> = if (size <= count) this else List(count) { this[it * (size - 1) / (count - 1)] }

/** How much of [spots] a box covers: 0 = it touches none, and 1 more for every spot whose middle is behind it. */
internal fun coveredBy(box: FittedRect, spots: List<Spot>): Double = spots.sumOf { spot ->
    val sideways = maxOf(box.left - spot.x, spot.x - (box.left + box.width), 0.0)
    val upright = maxOf(box.top - spot.y, spot.y - (box.top + box.height), 0.0)
    if (spot.radius <= 0.0) 0.0 else (1 - hypot(sideways, upright) / spot.radius).coerceAtLeast(0.0)
}

/**
 * The corner the box starts in, one for the whole video: at the top on the side away from the bar ([onLeft]) when it covers
 * nothing there, else a free corner at the bottom, else the other one at the top. None free = the one that covers least.
 */
internal fun automaticCorner(layout: NumbersLayout, spots: List<Spot>, onLeft: Boolean): NumbersPlace {
    val side = if (onLeft) 0f else 1f
    val corners = listOf(NumbersPlace(side, 0f), NumbersPlace(side, 1f), NumbersPlace(1f - side, 1f), NumbersPlace(1f - side, 0f))
    // The first of equal ones wins, so this order is also the one of the free corners.
    return corners.minBy { coveredBy(layout.boxAt(it), spots) }
}
