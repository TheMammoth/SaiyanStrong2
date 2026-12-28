package com.zudon.app.presentation.components

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import com.zudon.app.domain.util.SeededRandom
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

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

/**
 * The tools for the backgrounds of docs/new_levels/preview.html on [canvas], [width] × [height] px. The helper functions have the
 * preview's numbers, so both can be compared line by line. [unit] = 1/255 of the height.
 */
internal class LevelBrush(val canvas: Canvas, val width: Float, val height: Float) {
    val unit = height / 255f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    // 10 = the miter limit of a browser.
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeMiter = 10f }

    fun fillOf(color: Color): Paint = fill.apply { this.color = color.toArgb() }

    fun lineOf(color: Color, width: Float, join: Paint.Join = Paint.Join.MITER): Paint = line.apply {
        this.color = color.toArgb(); strokeWidth = width; strokeJoin = join
    }

    fun paper(color: Color) = canvas.drawRect(0f, 0f, width, height, fillOf(color))

    fun halftone(color: Color, step: Float, radius: Float) =
        canvas.drawPath(halftonePath(Size(width, height), step, radius).asAndroidPath(), fillOf(color))

    fun wedges(color: Color, count: Int = 72, x: Float = width / 2, y: Float = height / 2, inner: Float = 0.42f) =
        canvas.drawPath(wedgesPath(width, height, count, x, y, inner), fillOf(color))

    fun rotate(radians: Float) = canvas.rotate(Math.toDegrees(radians.toDouble()).toFloat())

    fun circle(x: Float, y: Float, radius: Float, color: Color) = canvas.drawCircle(x, y, radius, fillOf(color))

    fun oval(x: Float, y: Float, radiusX: Float, radiusY: Float, color: Color) =
        canvas.drawOval(x - radiusX, y - radiusY, x + radiusX, y + radiusY, fillOf(color))

    fun sparkle(x: Float, y: Float, radius: Float, color: Color) {
        val points = Array(8) { index ->
            val angle = index * PI.toFloat() / 4
            val reach = if (index % 2 == 1) radius * 0.22f else radius
            x + cos(angle) * reach to y + sin(angle) * reach
        }
        canvas.drawPath(polygon(*points), fillOf(color))
    }

    companion object {
        fun polygon(vararg points: Pair<Float, Float>) = Path().apply {
            points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
            close()
        }
    }
}
