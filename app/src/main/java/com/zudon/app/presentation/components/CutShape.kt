package com.zudon.app.presentation.components

import com.zudon.app.presentation.theme.Slant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** A point in px. */
data class Corner(val x: Float, val y: Float)

/**
 * A box in px, clockwise from the top left. [outer] = the edge of the ink line, [inner] = the fill inside it, [middle] = halfway
 * (for a dashed line), [bottom] = the part of [outer] at the bottom, [corners] = the four corners, for the ink.
 */
data class CutBox(
    val outer: List<Corner>, val inner: List<Corner>, val middle: List<Corner>, val bottom: List<Corner>, val corners: List<Corner>
)

/** The top edge of a slanted panel drops this much, in dp. */
const val SLANT_DROP_DP = 10f

private const val SIDES = 4
private const val TURN = 6.3f

/** The first points next to a corner are left out, or the two sides would cross: this many times the line. */
private const val CORNER_ROOM = 2.2f

/** Near a corner a side stays on its own half of it. Below 1, because the corners aren't exactly square. */
private const val OWN_HALF = 0.75f

/** How far a corner may move inwards, in dp. Not a share of the size: a panel that grows keeps its corners. */
internal fun maxCornerOffsetDp(widthDp: Float): Float = when {
    widthDp > 200f -> InkSizes.CORNER_WIDE
    widthDp >= 90f -> InkSizes.CORNER_MIDDLE
    else -> InkSizes.CORNER_NARROW
}

/** How far the line may reach into a box, in dp. */
internal fun maxInsideDp(widthDp: Float, heightDp: Float): Float =
    min(InkSizes.MAX_IN, min(widthDp, heightDp) * InkSizes.MAX_IN_SHARE)

/** One side: its points at the same places on the edge of the line and on the fill. The last corner belongs to the next side. */
private class Side(val from: Corner, val to: Corner, val outer: List<Corner>, val inner: List<Corner>)

/**
 * A box as if painted with a pen: every corner a little off, every side a little bent, the line thicker here and thinner there.
 * The same [seed] always gives the same box. Sizes in px, [line] = the normal line in px. The model is `box()` in
 * `docs/wet_ink/preview.html`, all numbers are in [InkSizes].
 */
fun cutBox(width: Float, height: Float, density: Float, seed: String, line: Float, slant: Slant = Slant.NONE): CutBox {
    val random = Random(seed.hashCode())
    val widthDp = width / density
    val heightDp = height / density
    val lineDp = min(line / density, min(widthDp, heightDp) * InkSizes.LINE_SHARE)
    val sides = boxSides(widthDp, heightDp, random, lineDp, slant)
    val inner = innerShape(sides, random, lineDp, widthDp, heightDp, slant)
    fun List<Corner>.toPx() = map { Corner(it.x * density, it.y * density) }
    return CutBox(
        outer = sides.flatMap { it.outer }.toPx(),
        inner = inner.toPx(),
        middle = sides.flatMap { side -> side.outer.zip(side.inner) { a, b -> Corner((a.x + b.x) / 2f, (a.y + b.y) / 2f) } }.toPx(),
        bottom = sides[2].outer.toPx(),
        corners = sides.map { it.from }.toPx()
    )
}

/** Only the top of a box, from the left to the right: the edge of the line, and the fill under it. For a sheet. */
internal fun cutTop(width: Float, density: Float, seed: String, line: Float): Pair<List<Corner>, List<Corner>> {
    val top = boxSides(width / density, SHEET_HEIGHT, Random(seed.hashCode()), line / density, Slant.NONE).first()
    fun List<Corner>.toPx() = map { Corner(it.x * density, it.y.coerceAtLeast(0f) * density) }
    return top.outer.toPx() to top.inner.toPx()
}

private const val SHEET_HEIGHT = 400f

private fun slantDrop(heightDp: Float) = min(SLANT_DROP_DP, heightDp / 3f)

private fun boxSides(width: Float, height: Float, random: Random, line: Float, slant: Slant): List<Side> {
    val short = min(width, height)
    // Small boxes stay readable: less bend, and neither the corners nor the line may eat them up.
    val small = min(1f, short / InkSizes.FULL_BEND_HEIGHT)
    val reach = min(maxCornerOffsetDp(width), short * InkSizes.CORNER_SHARE)
    val maxInside = maxInsideDp(width, height)
    val drop = slantDrop(height)
    fun next() = random.nextFloat()
    fun offset() = reach * (0.15f + 0.85f * next())

    val corners = listOf(
        Corner(offset(), offset() + if (slant == Slant.RIGHT) drop else 0f),
        Corner(width - offset(), offset() + if (slant == Slant.LEFT) drop else 0f),
        Corner(width - offset(), height - offset()),
        Corner(offset(), height - offset())
    )
    return corners.indices.map { i ->
        val from = corners[i]
        val to = corners[(i + 1) % SIDES]
        val dx = to.x - from.x
        val dy = to.y - from.y
        val length = hypot(dx, dy).coerceAtLeast(0.001f)
        // Points inwards.
        val nx = -dy / length
        val ny = dx / length
        val count = (length / InkSizes.POINT_EVERY).roundToInt().coerceIn(SIDES, InkSizes.MOST_POINTS)

        val mostBend = InkSizes.BEND * min(1f, length / InkSizes.FULL_BEND_LENGTH) * small
        val anyBend = (next() * 2f - 1f) * mostBend
        val thickness = line * (InkSizes.THINNEST + (InkSizes.THICKEST - InkSizes.THINNEST) * next())
        val tilt = (next() - 0.5f) * 2f * InkSizes.TILT
        val phases = List(4) { next() * TURN }
        val leastBend = mostBend * InkSizes.LEAST_BEND * if (next() < 0.5f) -1f else 1f
        val bend = if (abs(anyBend) < abs(leastBend)) leastBend else anyBend
        // Long waves: a side has one or a few of them.
        val waves = listOf(length / 190f + 0.35f, length / 85f + 0.4f, length / 130f + 0.4f, length / 55f + 0.3f)

        val outer = ArrayList<Corner>(count)
        val inner = ArrayList<Corner>(count)
        repeat(count) { k ->
            val t = k / count.toFloat()
            // Nothing wobbles at the corners.
            val calm = min(1f, min(t, 1f - t) * 7f)
            fun wave(n: Int) = sin(t * waves[n] * TURN + phases[n])
            val shift = bend * sin(PI.toFloat() * t) + InkSizes.WOBBLE * small * calm * (wave(0) * 0.65f + wave(1) * 0.35f)
            val thick = thickness * (1f + tilt * (t - 0.5f) * 2f + InkSizes.VARY * calm * (wave(2) * 0.7f + wave(3) * 0.3f))
            val x = (from.x + dx * t + nx * shift).coerceIn(-InkSizes.MAX_OUT, width + InkSizes.MAX_OUT)
            val y = (from.y + dy * t + ny * shift).coerceIn(-InkSizes.MAX_OUT, height + InkSizes.MAX_OUT)
            outer += Corner(x, y)
            val dropHere = if (i != 0) 0f else when (slant) {
                Slant.RIGHT -> drop * (1f - t)
                Slant.LEFT -> drop * t
                Slant.NONE -> 0f
            }
            inner += withinLimit(i, x + nx * thick, y + ny * thick, width, height, maxInside, dropHere)
        }
        Side(from, to, outer, inner)
    }
}

/** A point of the fill next to [side], not deeper in the box than [maxInside]. */
private fun withinLimit(side: Int, x: Float, y: Float, width: Float, height: Float, maxInside: Float, drop: Float) = when (side) {
    0 -> Corner(x, min(y, maxInside + drop))
    1 -> Corner(maxOf(x, width - maxInside), y)
    2 -> Corner(x, maxOf(y, height - maxInside))
    else -> Corner(min(x, maxInside), y)
}

/** The fill: whole corners, and between them the inner points of the sides. It never crosses itself. */
private fun innerShape(sides: List<Side>, random: Random, line: Float, width: Float, height: Float, slant: Slant): List<Corner> {
    val maxInside = maxInsideDp(width, height)
    val drop = slantDrop(height)
    return sides.flatMapIndexed { i, side ->
        val before = sides[(i + SIDES - 1) % SIDES].from
        val length = hypot(side.to.x - side.from.x, side.to.y - side.from.y).coerceAtLeast(0.001f)
        val lengthBefore = hypot(before.x - side.from.x, before.y - side.from.y).coerceAtLeast(0.001f)
        val inside = line * (0.8f + 0.5f * random.nextFloat())
        val x = side.from.x + (before.x - side.from.x) / lengthBefore * inside + (side.to.x - side.from.x) / length * inside
        val y = side.from.y + (before.y - side.from.y) / lengthBefore * inside + (side.to.y - side.from.y) / length * inside
        val dropHere = if (i == 0 && slant == Slant.RIGHT || i == 1 && slant == Slant.LEFT) drop else 0f
        val corner = Corner(
            if (i == 0 || i == 3) min(x, maxInside) else maxOf(x, width - maxInside),
            if (i < 2) min(y, maxInside + dropHere) else maxOf(y, height - maxInside)
        )

        val nx = -(side.to.y - side.from.y) / length
        val ny = (side.to.x - side.from.x) / length
        val room = line * CORNER_ROOM
        val points = side.inner.mapIndexedNotNull { k, point ->
            val along = k / side.inner.size.toFloat() * length
            if (along <= room || length - along <= room) return@mapIndexedNotNull null
            val depth = (point.x - side.from.x) * nx + (point.y - side.from.y) * ny
            val tooDeep = depth - OWN_HALF * min(along, length - along)
            if (tooDeep > 0f) Corner(point.x - nx * tooDeep, point.y - ny * tooDeep) else point
        }
        listOf(corner) + points
    }
}
