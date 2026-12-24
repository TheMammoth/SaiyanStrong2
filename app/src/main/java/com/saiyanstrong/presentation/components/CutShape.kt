package com.saiyanstrong.presentation.components

import com.saiyanstrong.presentation.theme.Slant
import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

/** A point in px. */
data class Corner(val x: Float, val y: Float)

/** Corners clockwise from the top left: the edge of the ink line, and the fill inside it. */
data class CutBox(val outer: List<Corner>, val inner: List<Corner>)

/** The top edge of a slanted panel drops this much, in dp. */
const val SLANT_DROP_DP = 10f

private const val THINNEST = 0.75f
private const val THICKEST = 1.45f

/** How far a corner may move inwards, in dp. Not a share of the size: a panel that grows keeps its corners. */
internal fun maxCornerOffsetDp(widthDp: Float): Float = when {
    widthDp > 200f -> 4f
    widthDp >= 90f -> 3f
    else -> 2f
}

/**
 * A box as if drawn with a pen: every corner a little off, each side of the line with its own thickness.
 * Straight lines only. The same [seed] always gives the same box. Sizes in px, [line] = the normal line in px.
 */
fun cutBox(width: Float, height: Float, density: Float, seed: String, line: Float, slant: Slant = Slant.NONE): CutBox {
    val random = Random(seed.hashCode())
    val short = min(width, height)
    // Very small boxes stay readable: neither the corners nor the line may eat them up.
    val reach = min(maxCornerOffsetDp(width / density) * density, short / 8f)
    val normal = min(line, short / 6f)
    val drop = min(SLANT_DROP_DP * density, height / 3f)

    fun offset() = reach * random.nextDouble(0.15, 1.0).toFloat()
    val topLeft = Corner(offset(), offset() + if (slant == Slant.RIGHT) drop else 0f)
    val topRight = Corner(width - offset(), offset() + if (slant == Slant.LEFT) drop else 0f)
    val bottomRight = Corner(width - offset(), height - offset())
    val bottomLeft = Corner(offset(), height - offset())
    val outer = listOf(topLeft, topRight, bottomRight, bottomLeft)

    // The inner edge of each side: moved inwards, a bit more at one end than at the other.
    val sides = outer.indices.map { i ->
        val thickness = random.nextDouble(THINNEST.toDouble(), THICKEST.toDouble()).toFloat()
        val taper = random.nextDouble(-0.15, 0.15).toFloat()
        fun at(share: Float) = normal * share.coerceIn(THINNEST, THICKEST)
        inwards(outer[i], outer[(i + 1) % 4], at(thickness - taper), at(thickness + taper))
    }
    val inner = sides.indices.map { i -> crossing(sides[(i + 3) % 4], sides[i]) }
    return CutBox(outer, inner)
}

/** The side [from]–[to] moved to the inside of the box (corners go clockwise). */
private fun inwards(from: Corner, to: Corner, atStart: Float, atEnd: Float): Pair<Corner, Corner> {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val length = hypot(dx, dy).coerceAtLeast(0.001f)
    val nx = -dy / length
    val ny = dx / length
    return Corner(from.x + nx * atStart, from.y + ny * atStart) to Corner(to.x + nx * atEnd, to.y + ny * atEnd)
}

private fun crossing(a: Pair<Corner, Corner>, b: Pair<Corner, Corner>): Corner {
    val ax = a.second.x - a.first.x
    val ay = a.second.y - a.first.y
    val bx = b.second.x - b.first.x
    val by = b.second.y - b.first.y
    val cross = ax * by - ay * bx
    if (cross == 0f) return b.first
    val t = ((b.first.x - a.first.x) * by - (b.first.y - a.first.y) * bx) / cross
    return Corner(a.first.x + ax * t, a.first.y + ay * t)
}
