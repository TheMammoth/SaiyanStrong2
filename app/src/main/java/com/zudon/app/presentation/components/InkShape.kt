package com.zudon.app.presentation.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** How much ink a box has. WET and LITTLE follow from its size; the other two are given by the caller. */
enum class BoxInk {
    /** Panels, cards, dialogs, big buttons: at one corner a few hairs, dry lines and two dots. */
    WET,
    /** Smaller buttons and labels: three short hairs at one corner. */
    LITTLE,
    /** Everything somebody reads or types in during a set: only the line. */
    CLEAN,
    /** Only the poster of a new PR and the page of a new level: like WET, and a few hairs at a second corner. */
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
        /** Room for everything a brush does. */
        val Spilled = InkRoom(12.dp, 12.dp)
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
 * The brush of [box] where a line ends thick, see `brush()` in `docs/calm_boxes/preview.html`. Sizes in px. [roomX] and [roomY]: no
 * ink further outside the box than this. The same [seed] always gives the same ink.
 */
fun inkShape(
    box: CutBox, width: Float, height: Float, density: Float, seed: String, kind: BoxInk, roomX: Float, roomY: Float
): InkShape {
    if (kind == BoxInk.CLEAN) return InkShape.None
    val random = Random("$seed ink".hashCode())
    val brush = Brush(box, width / density, height / density, density, roomX / density, roomY / density, random)
    val isBig = kind != BoxInk.LITTLE
    val (thickest, second) = box.ends.indices.sortedByDescending { box.ends[it].end }
    val spots = brush.hairs(thickest, if (isBig) InkSizes.HAIRS_WET else InkSizes.HAIRS_FEW, if (isBig) InkSizes.HAIR_WET else InkSizes.HAIR_LITTLE) +
        (if (isBig) brush.dots(thickest) else emptyList()) +
        (if (kind == BoxInk.SPILLED) brush.hairs(second, InkSizes.HAIRS_FEW, InkSizes.HAIR_SECOND) else emptyList())
    val dryLines = if (isBig) brush.dryLines(thickest) else emptyList()
    fun Corner.toPx() = Corner(x * density, y * density)
    return InkShape(spots.map { spot -> spot.map { it.toPx() } }, dryLines.map { (from, to) -> from.toPx() to to.toPx() })
}

/** Everything here is in dp. */
private class Brush(
    private val box: CutBox, private val width: Float, private val height: Float, private val density: Float,
    private val roomX: Float, private val roomY: Float, private val random: Random
) {
    /** A side with its direction and the way inwards. The brush leaves it at its end. */
    private inner class Way(private val side: Int) {
        private val start = box.outer[side].let { Corner(it.x / density, it.y / density) }
        private val end = box.outer[(side + 1) % 4].let { Corner(it.x / density, it.y / density) }
        val length = hypot(end.x - start.x, end.y - start.y).coerceAtLeast(0.001f)
        val thick = box.ends[side].end / density
        private val ux = (end.x - start.x) / length
        private val uy = (end.y - start.y) / length

        /** [along] = past the end, [inwards] = into the box. */
        fun at(along: Float, inwards: Float) = Corner(end.x + ux * along - uy * inwards, end.y + uy * along + ux * inwards)
    }

    /** Thin triangles next to each other, as wide as the line together. */
    fun hairs(side: Int, count: Int, longest: Float): List<List<Corner>> {
        val way = Way(side)
        return List(count) { k ->
            val inwards = way.thick * (k + 0.5f) / count
            val length = longest * (0.35f + 0.65f * random.nextFloat())
            val half = way.thick / count * 0.62f
            val turn = (random.nextFloat() - 0.5f) * 0.05f * (length + InkSizes.HAIR_BACK)
            listOf(way.at(-InkSizes.HAIR_BACK, inwards - half), way.at(length, inwards + turn), way.at(-InkSizes.HAIR_BACK, inwards + half))
                .map(::withinRoom)
        }
    }

    /** Next to the hairs, outside the box. */
    fun dots(side: Int): List<List<Corner>> {
        if (min(roomX, roomY) < InkSizes.LEAST_ROOM) return emptyList()
        val way = Way(side)
        return List(InkSizes.DOTS) {
            val radius = 0.6f + random.nextFloat() * 0.9f
            val centre = way.at(4f + random.nextFloat() * 7f, -2f - random.nextFloat() * 3f)
            val x = centre.x.coerceIn(radius - roomX, width + roomX - radius)
            val y = centre.y.coerceIn(radius - roomY, height + roomY - radius)
            List(DOT_POINTS) { step ->
                val angle = 2 * PI * step / DOT_POINTS
                Corner(x + (cos(angle) * radius).toFloat(), y + (sin(angle) * radius).toFloat())
            }
        }
    }

    /** Where the brush was dry: thin lines in the line before the corner. */
    fun dryLines(side: Int): List<Pair<Corner, Corner>> {
        val way = Way(side)
        return List(InkSizes.DRY_LINES) { k ->
            val inwards = way.thick * (0.25f + k * 0.25f)
            val back = 2f + random.nextFloat() * 8f
            val length = min(way.length * InkSizes.DRY_LINE_SHARE, 14f + random.nextFloat() * 26f)
            way.at(-back, inwards) to way.at(-back - length, inwards)
        }
    }

    private fun withinRoom(point: Corner) =
        Corner(point.x.coerceIn(-roomX, width + roomX), point.y.coerceIn(-roomY, height + roomY))
}

private const val DOT_POINTS = 10
