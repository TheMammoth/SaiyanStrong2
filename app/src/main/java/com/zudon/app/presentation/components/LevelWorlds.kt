package com.zudon.app.presentation.components

import android.graphics.Paint
import android.graphics.Path
import com.zudon.app.domain.util.SeededRandom
import com.zudon.app.presentation.components.LevelBrush.Companion.polygon
import com.zudon.app.presentation.theme.LevelColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// The two biggest levels of docs/new_levels/preview.html. Places are parts of the height, from the middle.

private class Slab(val x: Float, val height: Float, val width: Float, val tilt: Float)

private val SLABS = listOf(
    Slab(-0.36f, 0.15f, 0.09f, -0.35f), Slab(-0.27f, 0.09f, 0.07f, -0.2f), Slab(0.29f, 0.1f, 0.07f, 0.25f),
    Slab(0.38f, 0.17f, 0.1f, 0.38f), Slab(-0.44f, 0.08f, 0.06f, -0.5f), Slab(0.46f, 0.07f, 0.06f, 0.5f)
)

private class Crack(val x: Float, val angle: Float, val length: Float)

private val GROUND_CRACKS = listOf(
    Crack(0.1f, -0.1f, 0.36f), Crack(0.12f, 0.3f, 0.3f), Crack(-0.1f, 3.24f, 0.36f), Crack(-0.12f, 2.84f, 0.3f),
    Crack(0f, -1f, 0.1f), Crack(0f, 4.1f, 0.1f), Crack(0.02f, 1.2f, 0.12f), Crack(-0.03f, 2f, 0.12f)
)

/** A round thing at ([x], [y]). */
private class Spot(val x: Float, val y: Float, val size: Float)

private val FLYING_ROCKS = listOf(
    Spot(-0.46f, 0.6f, 0.05f), Spot(-0.38f, 0.36f, 0.03f), Spot(-0.5f, 0.2f, 0.024f), Spot(0.47f, 0.55f, 0.045f),
    Spot(0.4f, 0.33f, 0.028f), Spot(0.5f, 0.14f, 0.034f), Spot(-0.3f, 0.7f, 0.022f), Spot(0.31f, 0.72f, 0.026f)
)

/** The planet he stands on breaks under him, with a big sun behind him. */
internal fun LevelBrush.planetary() {
    val middle = width / 2
    paper(LevelColors.Orange)
    halftone(LevelColors.OrangeDots, 9 * unit, 1.7f * unit)
    wedges(LevelColors.Yellow, count = 40, y = height * 0.82f, inner = 0.1f)
    circle(middle, height * 0.45f, height * 0.37f, LevelColors.Cream)
    canvas.drawCircle(middle, height * 0.45f, height * 0.37f, lineOf(LevelColors.Line, 3.5f * unit))

    val radius = height * 0.95f
    val planetY = height * 0.86f + radius
    circle(middle, planetY, radius, LevelColors.Ground)
    canvas.save()
    canvas.clipPath(Path().apply { addCircle(middle, planetY, radius, Path.Direction.CW) })
    halftone(LevelColors.GroundDots, 8 * unit, 1.7f * unit)
    canvas.restore()
    canvas.drawCircle(middle, planetY, radius, lineOf(LevelColors.Line, 4 * unit))

    SLABS.forEach(::slab)
    val random = SeededRandom(12)
    GROUND_CRACKS.forEach { groundCrack(random, middle + it.x * height, height * 0.955f, it.angle, height * it.length) }
    FLYING_ROCKS.forEach { flyingRock(random, middle + it.x * height, it.y * height, it.size * height) }
}

/** A piece of the ground that stands up. */
private fun LevelBrush.slab(slab: Slab) {
    val wide = slab.width * height
    val high = slab.height * height
    val foot = height * 0.05f
    canvas.save()
    canvas.translate(width / 2 + slab.x * height, height * 0.9f + abs(slab.x) * height * 0.09f)
    rotate(slab.tilt)
    val shape = polygon(-wide / 2 to foot, -wide * 0.38f to -high * 0.7f, -wide * 0.05f to -high, wide * 0.42f to -high * 0.62f, wide / 2 to foot)
    canvas.drawPath(shape, fillOf(LevelColors.Ground))
    canvas.drawPath(shape, lineOf(LevelColors.Line, 4 * unit))
    canvas.drawPath(
        polygon(wide * 0.05f to foot, -wide * 0.05f to -high, wide * 0.42f to -high * 0.62f, wide / 2 to foot), fillOf(LevelColors.GroundShade)
    )
    canvas.restore()
}

/** Gets thinner towards its end and has a few short branches. */
private fun LevelBrush.groundCrack(random: SeededRandom, startX: Float, startY: Float, angle: Float, length: Float) {
    val steps = 5
    val part = length / steps
    var x = startX
    var y = startY
    repeat(steps) { index ->
        val direction = angle + (if (index % 2 == 1) 1 else -1) * (0.2f + random.next() * 0.45f)
        val nextX = x + cos(direction) * part
        val nextY = y + sin(direction) * part
        val lineWidth = 6 * unit * (1 - index / (steps + 0.6f))
        canvas.drawLine(x, y, nextX, nextY, lineOf(LevelColors.Line, lineWidth))
        if (index in 1..3 && random.next() > 0.4f) {
            val branch = direction + if (random.next() > 0.5f) 0.8f else -0.8f
            canvas.drawLine(nextX, nextY, nextX + cos(branch) * part * 0.8f, nextY + sin(branch) * part * 0.8f, lineOf(LevelColors.Line, lineWidth * 0.6f))
        }
        x = nextX
        y = nextY
    }
}

private fun LevelBrush.flyingRock(random: SeededRandom, x: Float, y: Float, size: Float) {
    val corners = Array(6) { index ->
        val angle = index * 1.047f + random.next() * 0.5f
        val reach = size * (0.75f + random.next() * 0.5f)
        x + cos(angle) * reach to y + sin(angle) * reach
    }
    val shape = polygon(*corners)
    canvas.drawPath(shape, fillOf(LevelColors.Ground))
    canvas.drawPath(shape, lineOf(LevelColors.Line, 3 * unit, join = Paint.Join.ROUND))
    canvas.drawPath(polygon(corners[0], corners[1], corners[2], x to y), fillOf(LevelColors.GroundShade))
}

private val GALAXY = listOf(
    0.36f to LevelColors.Indigo, 0.29f to LevelColors.Purple, 0.22f to LevelColors.Magenta, 0.15f to LevelColors.Orange, 0.09f to LevelColors.Yellow
)
/** Across the width and height of the picture; the size in units. */
private val BIG_STARS = listOf(Spot(0.12f, 0.14f, 11f), Spot(0.9f, 0.24f, 13f), Spot(0.08f, 0.62f, 8f), Spot(0.93f, 0.74f, 9f), Spot(0.78f, 0.07f, 7f))

/** The night sky with a galaxy. */
internal fun LevelBrush.cosmic() {
    val random = SeededRandom(5)
    paper(LevelColors.Space)
    halftone(LevelColors.SpaceDots, 9 * unit, 1.9f * unit)
    galaxy(random)
    repeat(46) {
        val x = random.next() * width
        val y = random.next() * height
        circle(x, y, unit * (0.5f + random.next() * 1.1f), LevelColors.White)
    }
    BIG_STARS.forEach { sparkle(it.x * width, it.y * height, it.size * unit, LevelColors.White) }
}

private fun LevelBrush.galaxy(random: SeededRandom) {
    canvas.save()
    canvas.translate(width / 2, height * 0.47f)
    rotate(-0.42f)
    canvas.scale(1f, 0.62f)
    GALAXY.forEach { (radius, color) -> circle(0f, 0f, radius * height, color) }
    val dots = 520
    repeat(2) { arm ->
        repeat(dots) { index ->
            val along = index / dots.toFloat()
            val angle = arm * PI.toFloat() + along * 6.6f
            val spread = height * (0.03f + 0.05f * along)
            val aside = (random.next() + random.next() + random.next() - 1.5f) * spread * 1.5f
            val reach = height * (0.2f + along * 0.58f) + aside
            val size = unit * (3.6f - 1.9f * along) * (0.45f + random.next() * 0.75f)
            val color = when {
                abs(aside) < spread * 0.35f -> if (along < 0.5f) LevelColors.PaleYellow else LevelColors.White
                along < 0.3f -> LevelColors.Yellow
                along < 0.65f -> LevelColors.Pink
                else -> LevelColors.Violet
            }
            oval(cos(angle) * reach, sin(angle) * reach, size, size * 1.6f, color)
        }
    }
    canvas.restore()
}
