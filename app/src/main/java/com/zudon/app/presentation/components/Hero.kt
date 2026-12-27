package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.zudon.app.presentation.theme.MangaNight

// The plate, and the brush for everything made of `HeroStroke`s. The lifters are in ExerciseArt.kt.

internal const val ART_WIDTH = 240f
internal const val ART_HEIGHT = 255f
private const val ART_BOTTOM = 5f
/** The line around the figure, in drawing units on each side. */
private const val OUTLINE = 3f
private const val PLATE_MIDDLE_Y = -122f
private const val PLATE_MIDDLE_RADIUS = 11f

/** A plate next to text, dark in both editions. [speedLines] = white lines around it. Decoration: no content description. */
@Composable
fun DarkPlate(modifier: Modifier = Modifier, speedLines: Boolean = false) {
    Spacer(modifier.clipDrawing().drawWithCache {
        val lines = if (speedLines) speedLinesPath(size) else null
        onDrawBehind {
            drawRect(MangaNight.paper)
            lines?.let { drawPath(it, MangaNight.ink) }
            drawDarkPlate()
        }
    })
}

/** On a dark background: a dark plate with light rings and a red middle. */
internal fun DrawScope.drawDarkPlate() {
    drawPlate(fill = MangaNight.paper, outline = MangaNight.ink)
    onArt { drawCircle(MangaNight.red, PLATE_MIDDLE_RADIUS, Offset(0f, PLATE_MIDDLE_Y)) }
}

/** Standing on the bottom edge: first wider in the outline colour, then in the fill colour. */
internal fun DrawScope.drawPlate(fill: Color, outline: Color) = onArt {
    PlateStrokes.forEach { if (!it.detail) drawOval(it, outline, OUTLINE) }
    PlateStrokes.forEach { drawOval(it, if (it.detail) outline else fill, 0f) }
}

internal fun shapePaths(strokes: List<HeroStroke>): Map<HeroStroke.Shape, Path> =
    strokes.filterIsInstance<HeroStroke.Shape>().associateWith { PathParser().parsePathString(it.path).toPath() }

/** Draws in the units of [HeroStroke]. */
internal fun DrawScope.onArt(block: DrawScope.() -> Unit) {
    val scale = minOf(size.width / ART_WIDTH, size.height / ART_HEIGHT)
    withTransform({
        translate(size.width / 2f, size.height - ART_BOTTOM * scale)
        scale(scale, scale, pivot = Offset.Zero)
    }, block)
}

internal fun DrawScope.drawStroke(stroke: HeroStroke, shapes: Map<HeroStroke.Shape, Path>, color: Color, grow: Float) {
    when (stroke) {
        is HeroStroke.Line -> drawLine(
            color, Offset(stroke.x1, stroke.y1), Offset(stroke.x2, stroke.y2), stroke.width + 2 * grow, StrokeCap.Round
        )
        is HeroStroke.Box -> drawRoundRect(
            color, Offset(stroke.x - grow, stroke.y - grow), Size(stroke.width + 2 * grow, stroke.height + 2 * grow), CornerRadius(2f)
        )
        is HeroStroke.Oval -> if (!stroke.detail) drawOval(stroke, color, grow)
        is HeroStroke.Shape -> shapes[stroke]?.let {
            drawPath(it, color)
            drawPath(it, color, style = Stroke(2f + 2 * grow, join = StrokeJoin.Round))
        }
    }
}

private fun DrawScope.drawOval(oval: HeroStroke.Oval, color: Color, grow: Float) {
    val rx = oval.rx + grow
    val ry = oval.ry + grow
    val topLeft = Offset(oval.cx - rx, oval.cy - ry)
    if (oval.strokeWidth > 0f) drawOval(color, topLeft, Size(2 * rx, 2 * ry), style = Stroke(oval.strokeWidth))
    else drawOval(color, topLeft, Size(2 * rx, 2 * ry))
}
