package com.zudon.app.presentation.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** How much ink a box has. WET and LITTLE follow from its size; the other two are given by the caller. */
enum class BoxInk {
    /** Panels, cards, dialogs, big buttons: a thick wet end with streaks, a drip and a few splashes. */
    WET,
    /** Smaller buttons and labels: a thicker end with a few streaks. */
    LITTLE,
    /** Everything somebody reads or types in during a set: only the bent line. */
    CLEAN,
    /** Only the poster of a new PR and the page of a new level. */
    SPILLED
}

/**
 * How far the ink of a box may go outside it: the gap to the next text, number or button. Give less than the default where
 * something stands closer.
 */
data class InkRoom(val horizontal: Dp = 12.dp, val vertical: Dp = 10.dp) {
    companion object {
        val Usual = InkRoom()
        /** Tiles and buttons that stand 8 dp apart. */
        val Tight = InkRoom(8.dp, 8.dp)
        /** Boxes in a list with 8 dp between them. */
        val InList = InkRoom(vertical = 8.dp)
        val Spilled = InkRoom(20.dp, 16.dp)
    }
}

/** In px. [spots] = closed shapes, all clockwise, in the colour of the line; [dryLines] = thin lines in the colour of the page. */
data class InkShape(val spots: List<List<Corner>>, val dryLines: List<Pair<Corner, Corner>>) {
    companion object {
        val None = InkShape(emptyList(), emptyList())
    }
}

/** [asked] = what the caller wants, null = by the size. [isPlain] = a dashed box, or one without a line to see. */
fun inkOf(widthDp: Float, heightDp: Float, asked: BoxInk?, isPlain: Boolean): BoxInk = when {
    isPlain || asked == BoxInk.CLEAN || heightDp < InkSizes.CLEAN_BELOW -> BoxInk.CLEAN
    asked == BoxInk.SPILLED -> BoxInk.SPILLED
    widthDp > InkSizes.WET_FROM_WIDTH && heightDp > InkSizes.WET_FROM_HEIGHT -> BoxInk.WET
    else -> BoxInk.LITTLE
}

/**
 * The ink of [box], see `spill()` and `slits()` in `docs/wet_ink/preview.html`. Sizes in px, [line] = the normal line. [roomX] and
 * [roomY]: no ink further outside the box than this. The same [seed] always gives the same ink.
 */
fun inkShape(
    box: CutBox, width: Float, height: Float, density: Float, seed: String, line: Float, kind: BoxInk, roomX: Float, roomY: Float
): InkShape {
    if (kind == BoxInk.CLEAN) return InkShape.None
    val inDp = { corners: List<Corner> -> corners.map { Corner(it.x / density, it.y / density) } }
    val ink = InkMaker(
        inDp(box.corners), inDp(box.bottom), width / density, height / density, line / density, kind, roomX / density, roomY / density
    )
    fun Corner.toPx() = Corner(x * density, y * density)
    val spots = ink.spots(Random("$seed ink".hashCode()))
    val dryLines = if (kind == BoxInk.LITTLE) emptyList() else ink.dryLines(Random("$seed dry".hashCode()))
    return InkShape(spots.map { spot -> spot.map { it.toPx() } }, dryLines.map { (a, b) -> a.toPx() to b.toPx() })
}

/** Everything here is in dp. */
private class InkMaker(
    private val corners: List<Corner>, private val bottom: List<Corner>, private val width: Float, private val height: Float,
    private val line: Float, private val kind: BoxInk, private val roomX: Float, private val roomY: Float
) {
    private val isBig = kind != BoxInk.LITTLE
    private val isSpilled = kind == BoxInk.SPILLED
    private val power = if (isSpilled) 1.5f else 1f
    private var wetSide = 0

    /** A side with its direction and the way inwards. The ink gathers at its end. */
    private inner class Way(side: Int) {
        val end = corners[(side + 1) % 4]
        private val start = corners[side]
        val length = hypot(end.x - start.x, end.y - start.y).coerceAtLeast(0.001f)
        val ux = (end.x - start.x) / length
        val uy = (end.y - start.y) / length
        val reach = min(if (isSpilled) InkSizes.STREAK_SPILLED else InkSizes.STREAK, if (side % 2 == 0) roomX else roomY)
        val thickEnd = min(length * 0.55f, if (isBig) InkSizes.THICK_END else InkSizes.THICK_END_LITTLE)

        /** [along] = past the end, [inwards] = into the box. */
        fun at(along: Float, inwards: Float) = Corner(end.x + ux * along - uy * inwards, end.y + uy * along + ux * inwards)
    }

    fun spots(random: Random): List<List<Corner>> {
        fun next() = random.nextFloat()
        val spots = mutableListOf<List<Corner>>()
        wetSide = floor(next() * 4f).toInt().coerceAtMost(3)
        repeat(if (isBig) 3 else 1) { n ->
            val way = Way((wetSide + n * if (next() < 0.5f) 1 else 3) % 4)
            val isWet = n == 0
            if (isWet) spots += thickEnd(way)
            val streaks = if (isWet && isBig) 6 else if (isWet) 4 else 3
            val spread = line * if (isWet) 1.9f else 1.2f
            repeat(streaks) { k ->
                val inwards = (k / (streaks - 1f) - 0.4f) * spread
                val length = min(way.reach, (4f + next() * if (isWet) 15f else 8f) * (if (isBig) 1f else 0.6f) * power)
                val turnX = (next() - 0.5f) * 0.07f
                val turnY = (next() - 0.5f) * 0.07f
                val half = 0.5f + next() * if (isWet) 1f else 0.6f
                val back = way.at(-2f, inwards)
                val tip = Corner(back.x + (way.ux + turnX) * (length + 2f), back.y + (way.uy + turnY) * (length + 2f))
                spots += listOf(way.at(-2f, inwards + half), tip, way.at(-2f, inwards - half))
            }
        }
        if (isBig && min(roomX, roomY) >= InkSizes.LEAST_ROOM) {
            repeat(if (isSpilled) 3 else 1) { n -> drip((n + next()) / if (isSpilled) 3 else 1, next(), next())?.let { spots += it } }
            repeat(if (isSpilled) 8 else 5) { spots += splash(next(), next(), next(), next()) }
        }
        return spots.map { spot -> clockwise(spot.map(::withinRoom)) }
    }

    /** The wet end of the line: it gets thicker towards the corner. */
    private fun thickEnd(way: Way): List<Corner> {
        // Not deeper than the line of the box may go, or it would touch the text.
        val most = maxInsideDp(width, height) - min(maxCornerOffsetDp(width), min(width, height) * InkSizes.CORNER_SHARE)
        val thick = min(line * (if (isBig) 1.5f else 1f) * min(1.25f, power + 0.25f), most)
        val back = way.thickEnd
        val begin = way.at(-back, 0f)
        return curve(begin, way.at(-back * 0.4f, -thick * 0.5f), way.at(min(3f, way.reach), -thick * 0.75f)) +
            curve(way.at(min(2f, way.reach), thick), way.at(-back * 0.5f, thick * 0.7f), begin)
    }

    /** Hangs at the bottom line. [place], [long] and [wide] from 0 to 1. null = no room for one. */
    private fun drip(place: Float, long: Float, wide: Float): List<Corner>? {
        val left = corners[3]
        val right = corners[2]
        val x = left.x + (right.x - left.x) * (0.1f + 0.8f * place)
        val y = bottom.minBy { abs(it.x - x) }.y - 1.5f
        val half = 1.3f + wide * 0.9f
        // The drop at its end is 2.125 times this high.
        val most = height + min(if (isSpilled) InkSizes.DRIP_SPILLED else InkSizes.DRIP, roomY) - y - half * 2.125f
        val length = min((5f + long * 8f) * if (isSpilled) 1.25f else 1f, most / 0.6f)
        if (length < 2f) return null
        val neck = y + length * 0.6f
        val drop = (0..10).map { step ->
            // Around the bottom, from the left to the right.
            val angle = (224.4 - 268.8 * step / 10) * PI / 180
            Corner(x + (cos(angle) * half * 1.05).toFloat(), neck + half * 0.875f + (sin(angle) * half * 1.25).toFloat())
        }
        return curve(Corner(x - half * 3.2f, y), Corner(x - half, y + 1f), drop.first()) + drop.drop(1) +
            curve(drop.last(), Corner(x + half, y + 1f), Corner(x + half * 3.2f, y)).drop(1)
    }

    /** A small spot next to the wet corner. */
    private fun splash(size: Float, x: Float, back: Float, y: Float): List<Corner> {
        val corner = corners[(wetSide + 1) % 4]
        val outX = if (corner.x > width / 2f) 1f else -1f
        val outY = if (corner.y > height / 2f) 1f else -1f
        val radius = 0.5f + size * size * 2.1f * power
        val limitX = roomX - radius
        val limitY = roomY - radius
        val centreX = (corner.x + outX * (x * 9f - 4f) - outX * back * 26f).coerceIn(-limitX, width + limitX)
        val centreY = (corner.y + outY * (3f + y * 6f * power)).coerceIn(-limitY, height + limitY)
        return List(10) { step ->
            val angle = 2 * PI * step / 10
            Corner(centreX + (cos(angle) * radius).toFloat(), centreY + (sin(angle) * radius * 0.85).toFloat())
        }
    }

    /** Where the brush was dry: thin lines, only inside the thick end. After [spots]. */
    fun dryLines(random: Random): List<Pair<Corner, Corner>> {
        val way = Way(wetSide)
        return List(InkSizes.DRY_LINES) { k ->
            val inwards = line * (-0.35f + k * 0.42f)
            val from = (6f + random.nextFloat() * 30f).coerceAtMost(way.thickEnd * 0.5f)
            val to = (from + 10f + random.nextFloat() * 24f).coerceAtMost(way.thickEnd * 0.9f)
            way.at(-from, inwards) to way.at(-to, inwards)
        }
    }

    private fun withinRoom(point: Corner) =
        Corner(point.x.coerceIn(-roomX, width + roomX), point.y.coerceIn(-roomY, height + roomY))
}

private const val CURVE_STEPS = 6

/** A curve from [from] to [to], pulled to [pull]. */
private fun curve(from: Corner, pull: Corner, to: Corner): List<Corner> = (0..CURVE_STEPS).map { step ->
    val t = step / CURVE_STEPS.toFloat()
    val s = 1f - t
    Corner(s * s * from.x + 2 * s * t * pull.x + t * t * to.x, s * s * from.y + 2 * s * t * pull.y + t * t * to.y)
}

/** All spots go the same way round, or two that lie over each other would leave a hole in the path. */
private fun clockwise(spot: List<Corner>): List<Corner> {
    val area = spot.indices.sumOf { i ->
        val a = spot[i]
        val b = spot[(i + 1) % spot.size]
        (a.x * b.y - b.x * a.y).toDouble()
    }
    return if (area < 0) spot.reversed() else spot
}
