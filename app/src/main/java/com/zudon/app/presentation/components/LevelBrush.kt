package com.zudon.app.presentation.components

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.SeededRandom
import com.zudon.app.presentation.theme.LevelColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val HERO_FEET = 5f
/** The first strokes of the pose are the body, the rest is the bar with its plates. */
internal const val BODY_STROKES = 12
private const val EYE_Y = -174f

/** Wedges from the edge of a picture of [width] × [height] towards ([x], [y]); [inner] = how near they come at least. */
internal fun wedgesPath(width: Float, height: Float, count: Int, x: Float, y: Float, inner: Float): Path {
    val random = SeededRandom(7)
    val reach = hypot(width, height) * 0.62f
    val path = Path()
    repeat(count) { index ->
        val angle = 6.283f * (index + (random.next() - 0.5f) * 0.6f) / count
        val half = PI.toFloat() / count * (0.25f + random.next() * 0.55f)
        val near = reach * (inner + random.next() * 0.26f)
        path.moveTo(x + cos(angle - half) * reach * 1.3f, y + sin(angle - half) * reach * 1.3f)
        path.lineTo(x + cos(angle + half) * reach * 1.3f, y + sin(angle + half) * reach * 1.3f)
        path.lineTo(x + cos(angle) * near, y + sin(angle) * near)
        path.close()
    }
    return path
}

/** A line around the body or the iron: [grow] = how far it comes out on each side. */
internal class Outline(val color: Color, val grow: Float)

/** How wide the arms and legs ([limbs]) and the chest ([torso]) are, next to the drawing in `HeroStrokes.kt`. */
internal class Build(val limbs: Float, val torso: Float)

/** The bar, with [plates] on each side. */
internal class Iron(val fill: Color, val line: Color, val grow: Float = 3f, val plates: Int = 3)

/**
 * The tools of docs/levels/preview.html on [canvas], [width] × [height] px. The helper functions have the preview's numbers,
 * so both can be compared line by line. [unit] = 1/255 of the height. The background goes on for [room] px on every side: there a
 * hand-cut frame may cover the picture, and the lifter stays out of it.
 */
internal class LevelBrush(val canvas: Canvas, val width: Float, val height: Float, val room: Float = 0f) {
    val unit = height / 255f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    // 10 = the miter limit of a browser.
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeMiter = 10f }
    private val strokes = strokesOf(HeroPose.PRESS)
    private val body = strokes.take(BODY_STROKES)
    private val iron = strokes.drop(BODY_STROKES)
    private val torsoPaths = strokes.filterIsInstance<HeroStroke.Shape>().associateWith { PathParser().parsePathString(it.path).toPath().asAndroidPath() }

    fun fillOf(color: Color): Paint = fill.apply { this.color = color.toArgb() }

    fun lineOf(color: Color, width: Float, cap: Paint.Cap = Paint.Cap.BUTT, join: Paint.Join = Paint.Join.MITER): Paint = line.apply {
        this.color = color.toArgb(); strokeWidth = width; strokeCap = cap; strokeJoin = join
    }

    fun paper(color: Color) = canvas.drawRect(-room, -room, width + room, height + room, fillOf(color))

    fun halftone(color: Color, step: Float, radius: Float) {
        // Whole steps, so the dots stay where they are without room.
        val before = ceil(room / step) * step
        val dots = halftonePath(Size(width + 2 * before, height + 2 * before), step, radius).asAndroidPath()
        dots.offset(-before, -before)
        canvas.drawPath(dots, fillOf(color))
    }

    fun wedges(color: Color, count: Int = 72, x: Float = width / 2, y: Float = height / 2, inner: Float = 0.42f) =
        canvas.drawPath(wedgesPath(width, height, count, x, y, inner), fillOf(color))

    /** Draws in the units of [HeroStroke], standing on the bottom edge. */
    fun onHero(block: () -> Unit) {
        val scale = min(width / ART_WIDTH, height / ART_HEIGHT)
        canvas.save()
        canvas.translate(width / 2, height - HERO_FEET * scale)
        canvas.scale(scale, scale)
        block()
        canvas.restore()
    }

    /**
     * The lifter: the [outlines] around his body, the body filled by [paint] (cut off at its shape), [onTop] (his muscles and
     * eyes), then the bar in front of him.
     */
    fun lifter(build: Build, iron: Iron, outlines: List<Outline>, onTop: () -> Unit = {}, paint: () -> Unit) {
        onHero {
            outlines.forEach { outline -> body.forEach { stroke(it, outline.color, outline.grow, build) } }
            cutOut({ body.forEach { stroke(it, LevelColors.Line, 0f, build) } }, paint)
            onTop()
            val shown = this.iron.filter { it !is HeroStroke.Box || abs(it.x + it.width / 2) <= 78 + (iron.plates - 1) * 10 + 1 }
            shown.forEach { stroke(it, iron.line, iron.grow) }
            shown.forEach { stroke(it, iron.fill, 0f) }
        }
    }

    /** Body and bar in one colour, as they are in the drawing. */
    fun silhouette(color: Color, grow: Float) = strokes.forEach { stroke(it, color, grow) }

    /** [paint] is only seen where [shape] is. */
    fun cutOut(shape: () -> Unit, paint: () -> Unit) {
        val layer = canvas.saveLayer(null, null)
        shape()
        val inside = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        fill.xfermode = inside
        line.xfermode = inside
        paint()
        fill.xfermode = null
        line.xfermode = null
        canvas.restoreToCount(layer)
    }

    private fun stroke(stroke: HeroStroke, color: Color, grow: Float, build: Build = Build(1f, 1f)) {
        when (stroke) {
            is HeroStroke.Line -> canvas.drawLine(
                stroke.x1, stroke.y1, stroke.x2, stroke.y2, lineOf(color, stroke.width * build.limbs + 2 * grow, Paint.Cap.ROUND)
            )
            is HeroStroke.Box -> canvas.drawRect(
                stroke.x - grow, stroke.y - grow, stroke.x + stroke.width + grow, stroke.y + stroke.height + grow, fillOf(color)
            )
            is HeroStroke.Oval -> oval(stroke.cx, stroke.cy, stroke.rx + grow, stroke.ry + grow, color)
            is HeroStroke.Shape -> {
                val path = torsoPaths.getValue(stroke)
                canvas.save()
                canvas.scale(build.torso, 1f)
                canvas.drawPath(path, fillOf(color))
                canvas.drawPath(path, lineOf(color, 2 + 2 * grow, join = Paint.Join.ROUND))
                canvas.restore()
            }
        }
    }

    fun rotate(radians: Float, x: Float = 0f, y: Float = 0f) = canvas.rotate(Math.toDegrees(radians.toDouble()).toFloat(), x, y)

    fun circle(x: Float, y: Float, radius: Float, color: Color) = canvas.drawCircle(x, y, radius, fillOf(color))

    fun oval(x: Float, y: Float, radiusX: Float, radiusY: Float, color: Color) =
        canvas.drawOval(x - radiusX, y - radiusY, x + radiusX, y + radiusY, fillOf(color))

    /** The whole body, for the ground colour of its texture. */
    fun wholeBody(color: Color) = canvas.drawRect(-130f, -260f, 130f, 20f, fillOf(color))

    /** A grid of dots over the body. [radius] by place, for shade. */
    fun bodyDots(color: Color, step: Int, shift: (row: Int) -> Float, radius: (x: Float, y: Float) -> Float) {
        val path = Path()
        for ((row, y) in (-250 until 5 step step).withIndex()) {
            var x = -120f + shift(row)
            while (x < 120f) {
                path.addCircle(x, y.toFloat(), radius(x, y.toFloat()), Path.Direction.CW)
                x += step
            }
        }
        canvas.drawPath(path, fillOf(color))
    }

    fun muscles(color: Color, torso: Float, lineWidth: Float) {
        canvas.save()
        canvas.scale(torso, 1f)
        val path = Path()
        path.moveTo(0f, -142f)
        path.lineTo(0f, -90f)
        for (side in SIDES) {
            path.moveTo(side * 31, -137f)
            path.quadTo(side * 29, -119f, side * 3, -122f)
            path.moveTo(side * 24, -117f)
            path.lineTo(side * 15, -88f)
            for (y in listOf(-112f, -103f, -94f)) {
                path.moveTo(side * 3, y)
                path.lineTo(side * 11, y - 1)
            }
        }
        canvas.drawPath(path, lineOf(color, lineWidth, Paint.Cap.ROUND))
        canvas.restore()
    }

    fun eyes(color: Color) = SIDES.forEach { side ->
        canvas.drawPath(polygon(side * 2.2f to EYE_Y + 1, side * 9 to EYE_Y - 3.5f, side * 8 to EYE_Y + 2), fillOf(color))
    }

    /** A bolt of lightning, or a crack, from ([x], [y]) towards [angle]. */
    fun zigzag(x: Float, y: Float, angle: Float, length: Float, steps: Int, paint: Paint) {
        val path = Path()
        path.moveTo(x, y)
        for (index in 1..steps) {
            val along = length * index / steps
            val aside = if (index == steps) 0f else (if (index % 2 == 1) 1 else -1) * length / steps * 0.42f
            path.lineTo(x + cos(angle) * along - sin(angle) * aside, y + sin(angle) * along + cos(angle) * aside)
        }
        canvas.drawPath(path, paint)
    }

    fun sparkle(x: Float, y: Float, radius: Float, color: Color) {
        val points = Array(8) { index ->
            val angle = index * PI.toFloat() / 4
            val reach = if (index % 2 == 1) radius * 0.22f else radius
            x + cos(angle) * reach to y + sin(angle) * reach
        }
        canvas.drawPath(polygon(*points), fillOf(color))
    }

    companion object {
        val SIDES = listOf(-1f, 1f)

        fun polygon(vararg points: Pair<Float, Float>) = Path().apply {
            points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
            close()
        }
    }
}
