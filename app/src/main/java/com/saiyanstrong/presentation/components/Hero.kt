package com.saiyanstrong.presentation.components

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
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.presentation.theme.FullColour
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.MangaColors
import com.saiyanstrong.presentation.theme.MangaNight

internal const val ART_WIDTH = 240f
internal const val ART_HEIGHT = 255f
private const val ART_BOTTOM = 5f
/** The line around the figure, in drawing units on each side. */
private const val OUTLINE = 3f
private const val PLATE_MIDDLE_Y = -122f
private const val PLATE_MIDDLE_RADIUS = 11f

/**
 * The lifter in one of the poses, drawn richer with every stage. Decoration: no content description.
 * [speedLines] = speed lines around the figure at Sketch and Ink too, whose own background is plain.
 */
@Composable
fun Hero(pose: HeroPose, stage: SaiyanStage, modifier: Modifier = Modifier, speedLines: Boolean = false) {
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val isPlain = stage == SaiyanStage.BASE || stage == SaiyanStage.SSJ1
        val background = backgroundOf(if (speedLines && isPlain) SaiyanStage.SSJ3 else stage, colors, size, 1.dp.toPx())
        val figure = figureColors(stage, colors)
        val strokes = strokesOf(pose)
        val shapes = shapePaths(strokes)
        onDrawBehind {
            background()
            drawHero(strokes, shapes, fill = figure.first, outline = figure.second)
        }
    })
}

/** A small drawing next to text, dark in both editions. [speedLines] = white lines around it. */
@Composable
fun DarkDrawing(pose: HeroPose, modifier: Modifier = Modifier, speedLines: Boolean = false) {
    Spacer(modifier.clipDrawing().drawWithCache {
        val lines = if (speedLines) speedLinesPath(size) else null
        val strokes = strokesOf(pose)
        val shapes = shapePaths(strokes)
        onDrawBehind {
            drawRect(MangaNight.paper)
            lines?.let { drawPath(it, MangaNight.ink) }
            drawDarkHero(pose, strokes, shapes)
        }
    })
}

/** On a dark background: the plate is a dark plate with light rings and a red middle, a lifter is light. */
internal fun DrawScope.drawDarkHero(pose: HeroPose, strokes: List<HeroStroke>, shapes: Map<HeroStroke.Shape, Path>) {
    if (pose != HeroPose.PLATE) return drawHero(strokes, shapes, fill = MangaNight.ink, outline = MangaNight.paper)
    drawHero(strokes, shapes, fill = MangaNight.paper, outline = MangaNight.ink)
    onArt { drawCircle(MangaNight.red, PLATE_MIDDLE_RADIUS, Offset(0f, PLATE_MIDDLE_Y)) }
}

/** Fill and outline of the figure. */
private fun figureColors(stage: SaiyanStage, colors: MangaColors): Pair<Color, Color> = when (stage) {
    SaiyanStage.BASE -> colors.panel to colors.muted
    SaiyanStage.SSJ1 -> colors.panel to colors.ink
    SaiyanStage.SSJ2, SaiyanStage.SSJ3 -> colors.ink to colors.panel
    SaiyanStage.SSJ_GOD -> FullColour.White to FullColour.Line
    SaiyanStage.ULTRA -> FullColour.Suit to FullColour.White
}

private fun backgroundOf(stage: SaiyanStage, colors: MangaColors, size: Size, dp: Float): DrawScope.() -> Unit = when (stage) {
    // Help lines of a sketch.
    SaiyanStage.BASE -> {
        {
            val middle = Offset(size.width / 2f, size.height / 2f)
            drawRect(colors.panel)
            drawLine(colors.muted, Offset(0f, middle.y), Offset(size.width, middle.y), dp)
            drawLine(colors.muted, Offset(middle.x, 0f), Offset(middle.x, size.height), dp)
            drawCircle(colors.muted, size.height * 0.24f, middle, style = Stroke(dp))
        }
    }
    SaiyanStage.SSJ1 -> {
        { drawRect(colors.panel) }
    }
    SaiyanStage.SSJ2 -> {
        val dots = halftonePath(size, 8 * dp, 1.4f * dp);
        { drawRect(colors.panel); drawPath(dots, colors.ink) }
    }
    SaiyanStage.SSJ3 -> {
        val lines = speedLinesPath(size);
        { drawRect(colors.panel); drawPath(lines, colors.ink) }
    }
    SaiyanStage.SSJ_GOD -> {
        val lines = speedLinesPath(size);
        { drawRect(colors.red); drawPath(lines, FullColour.Line) }
    }
    SaiyanStage.ULTRA -> {
        val dots = halftonePath(size, 8 * dp, 1.2f * dp)
        val star = burstPath(size, points = 12)
        val core = burstPath(size, inset = size.minDimension * 0.14f, points = 12);
        {
            drawRect(FullColour.Sky)
            drawPath(dots, FullColour.SkyDots)
            drawPath(star, FullColour.Yellow)
            drawPath(star, FullColour.Line, style = Stroke(3 * dp, join = StrokeJoin.Miter))
            drawPath(core, FullColour.Orange)
        }
    }
}

internal fun shapePaths(strokes: List<HeroStroke>): Map<HeroStroke.Shape, Path> =
    strokes.filterIsInstance<HeroStroke.Shape>().associateWith { PathParser().parsePathString(it.path).toPath() }

/** The whole figure, standing on the bottom edge: first wider in the outline colour, then in the fill colour. */
internal fun DrawScope.drawHero(strokes: List<HeroStroke>, shapes: Map<HeroStroke.Shape, Path>, fill: Color, outline: Color) {
    onArt {
        strokes.forEach { drawStroke(it, shapes, outline, OUTLINE) }
        strokes.forEach { drawStroke(it, shapes, fill, 0f) }
        strokes.filterIsInstance<HeroStroke.Oval>().filter { it.detail }.forEach { drawOval(it, outline, 0f) }
    }
}

/** Draws in the units of [HeroStroke]. */
internal fun DrawScope.onArt(block: DrawScope.() -> Unit) {
    val scale = minOf(size.width / ART_WIDTH, size.height / ART_HEIGHT)
    withTransform({
        translate(size.width / 2f, size.height - ART_BOTTOM * scale)
        scale(scale, scale, pivot = Offset.Zero)
    }, block)
}

private fun DrawScope.drawStroke(stroke: HeroStroke, shapes: Map<HeroStroke.Shape, Path>, color: Color, grow: Float) {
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
