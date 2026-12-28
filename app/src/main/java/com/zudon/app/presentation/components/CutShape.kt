package com.zudon.app.presentation.components

import com.zudon.app.presentation.theme.Slant
import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

/** A point in px. */
data class Corner(val x: Float, val y: Float)

/** The thickness of a line in px where it [start]s and where it [end]s, clockwise around the box. */
data class LineEnds(val start: Float, val end: Float)

/**
 * A box in px, always four corners clockwise from the top left. [outer] = the edge of the ink line, [inner] = the fill inside it,
 * [middle] = halfway in a line that is the same everywhere (for a dashed one). [ends] = the line of the top, right, bottom and left.
 */
data class CutBox(val outer: List<Corner>, val inner: List<Corner>, val middle: List<Corner>, val ends: List<LineEnds>)

/** The top edge of a slanted panel drops this much, in dp. */
const val SLANT_DROP_DP = 10f

private const val SIDES = 4

/** How far a corner may stand inwards, in dp. Not a share of the size: a panel that grows keeps its corners. */
internal fun maxCornerOffsetDp(widthDp: Float): Float = when {
    widthDp > 200f -> InkSizes.CORNER_WIDE
    widthDp >= 90f -> InkSizes.CORNER_MIDDLE
    else -> InkSizes.CORNER_NARROW
}

/** How far the line may reach into a box, in dp. */
internal fun maxInsideDp(widthDp: Float, heightDp: Float): Float =
    min(InkSizes.MAX_IN, min(widthDp, heightDp) * InkSizes.MAX_IN_SHARE)

/**
 * A rectangle cut by hand with a ruler: four straight sides, none level and none as long as the one across from it, and every line
 * gets thicker or thinner from its start to its end. The same [seed] always gives the same box. Sizes in px, [line] = the normal
 * line in px. The model is `box()` in `docs/calm_boxes/preview.html`, all numbers are in [InkSizes].
 */
fun cutBox(width: Float, height: Float, density: Float, seed: String, line: Float, slant: Slant = Slant.NONE): CutBox {
    val random = Random(seed.hashCode())
    val widthDp = width / density
    val heightDp = height / density
    val short = min(widthDp, heightDp)
    val lineDp = min(line / density, short * InkSizes.LINE_SHARE)
    // The corners give way, not the line.
    val most = maxInsideDp(widthDp, heightDp) - lineDp * InkSizes.THICKEST - InkSizes.SPARE
    val far = minOf(maxCornerOffsetDp(widthDp), short * InkSizes.CORNER_SHARE, most).coerceAtLeast(0f)

    val deep = random.nextInt(SIDES)
    fun offset(corner: Int) = far * when (corner) {
        deep -> random.between(InkSizes.FAR_CORNER)
        (deep + 2) % SIDES -> random.between(InkSizes.CORNER_ACROSS)
        else -> random.between(InkSizes.OTHER_CORNERS)
    }
    val drop = min(SLANT_DROP_DP, heightDp / 3f)
    val outer = listOf(
        Corner(offset(0), offset(0) + if (slant == Slant.RIGHT) drop else 0f),
        Corner(widthDp - offset(1), offset(1) + if (slant == Slant.LEFT) drop else 0f),
        Corner(widthDp - offset(2), heightDp - offset(2)),
        Corner(offset(3), heightDp - offset(3))
    )
    // The top and bottom go one way, the left and right the other.
    val isFlipped = random.nextBoolean()
    val ends = List(SIDES) { random.lineEnds(lineDp, isThickAtEnd = (it % 2 == 0) == isFlipped) }

    fun List<Corner>.toPx() = map { Corner(it.x * density, it.y * density) }
    return CutBox(
        outer = outer.toPx(),
        inner = innerCorners(outer, ends).toPx(),
        middle = innerCorners(outer, List(SIDES) { LineEnds(lineDp / 2f, lineDp / 2f) }).toPx(),
        ends = ends.map { LineEnds(it.start * density, it.end * density) }
    )
}

/**
 * Only the top of a box, from the left to the right: the edge of the line, and the fill under it. For a sheet. One straight line, a
 * little higher on one side, that gets thicker to one end.
 */
internal fun cutTop(width: Float, density: Float, seed: String, line: Float): Pair<List<Corner>, List<Corner>> {
    val random = Random(seed.hashCode())
    val far = min(InkSizes.CORNER_WIDE, InkSizes.MAX_IN - line / density * InkSizes.THICKEST) * density
    val low = far * random.between(InkSizes.FAR_CORNER)
    val high = far * random.between(InkSizes.OTHER_CORNERS)
    val (left, right) = if (random.nextBoolean()) low to high else high to low
    val ends = random.lineEnds(line, isThickAtEnd = random.nextBoolean())
    return listOf(Corner(0f, left), Corner(width, right)) to listOf(Corner(0f, left + ends.start), Corner(width, right + ends.end))
}

private fun Random.between(range: ClosedFloatingPointRange<Float>) = range.start + (range.endInclusive - range.start) * nextFloat()

private fun Random.lineEnds(line: Float, isThickAtEnd: Boolean): LineEnds {
    val thin = line * between(InkSizes.THIN_END)
    val thick = line * between(InkSizes.THICK_END)
    return if (isThickAtEnd) LineEnds(thin, thick) else LineEnds(thick, thin)
}

/** The corners where the inner edges of two sides meet. */
private fun innerCorners(outer: List<Corner>, ends: List<LineEnds>): List<Corner> {
    val edges = outer.mapIndexed { i, from ->
        val to = outer[(i + 1) % SIDES]
        val length = hypot(to.x - from.x, to.y - from.y).coerceAtLeast(0.001f)
        // Points inwards.
        val nx = -(to.y - from.y) / length
        val ny = (to.x - from.x) / length
        val (start, end) = ends[i]
        Corner(from.x + nx * start, from.y + ny * start) to Corner(to.x + nx * end, to.y + ny * end)
    }
    return edges.mapIndexed { i, edge -> meet(edges[(i + SIDES - 1) % SIDES], edge) }
}

/** Where two lines cross. Two sides of a box are never parallel. */
private fun meet(first: Pair<Corner, Corner>, second: Pair<Corner, Corner>): Corner {
    val ax = first.second.x - first.first.x
    val ay = first.second.y - first.first.y
    val bx = second.second.x - second.first.x
    val by = second.second.y - second.first.y
    val cross = ax * by - ay * bx
    if (cross == 0f) return second.first
    val along = ((second.first.x - first.first.x) * by - (second.first.y - first.first.y) * bx) / cross
    return Corner(first.first.x + ax * along, first.first.y + ay * along)
}
