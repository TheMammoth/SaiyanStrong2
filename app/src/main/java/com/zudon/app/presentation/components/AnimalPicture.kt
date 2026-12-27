package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.zudon.app.domain.util.Animal
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.presentation.theme.LocalManga

// Sizes of docs/fixes/preview.html.
private const val SCENE_WIDTH = 300f
private const val SCENE_HEIGHT = 330f
private const val SCENE_FEET = 4f
private const val LIFTER_SCALE = 0.8f
private const val ANIMAL_SCALE = 1.12f
/** The height of his hands. */
private const val HANDS_Y = -211f
private const val OUTLINE = 4f
/** An animal in the colour of the paper: its ink line, and the light line around that. */
private const val INK_LINE = 3.4f
private const val INK_OUTLINE = 7f

/** The lifter with [animal] over his head on speed lines, inside a `cutBox(clip = true)`. Decoration: no content description. */
@Composable
internal fun AnimalPicture(animal: Animal, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val lines = wedgesPath(size.width, size.height, count = 84, x = size.width / 2, y = size.height * 0.42f, inner = 0.55f).asComposePath()
        val lifter = strokesOf(HeroPose.PRESS).take(BODY_STROKES)
        val lifterShapes = shapePaths(lifter)
        val drawing = drawingOf(animal)
        val animalShapes = animalPaths(drawing.body)
        // On white paper the polar bear is white with a black line; at night he is light like the others.
        val isWhite = animal == Animal.POLAR_BEAR && !colors.isNight
        val room = minOf(FrameRoom.toPx(), size.minDimension / 6)
        val scale = minOf((size.width - 2 * room) / SCENE_WIDTH, (size.height - 2 * room) / SCENE_HEIGHT)
        onDrawBehind {
            drawRect(colors.panel)
            drawPath(lines, colors.ink)
            withTransform({
                translate(size.width / 2, size.height - room - SCENE_FEET * scale)
                scale(scale * LIFTER_SCALE, scale * LIFTER_SCALE, pivot = Offset.Zero)
            }) {
                lifter.forEach { drawStroke(it, lifterShapes, colors.panel, OUTLINE) }
                lifter.forEach { drawStroke(it, lifterShapes, colors.ink, 0f) }
                withTransform({
                    translate(0f, HANDS_Y)
                    scale(ANIMAL_SCALE, ANIMAL_SCALE, pivot = Offset.Zero)
                    translate(drawing.shiftX, drawing.shiftY)
                }) { drawAnimal(drawing, animalShapes, colors.ink, colors.panel, isWhite) }
            }
        }
    })
}

private fun DrawScope.drawAnimal(drawing: AnimalDrawing, shapes: Map<AnimalStroke, Path>, ink: Color, paper: Color, isWhite: Boolean) {
    val fill = if (isWhite) paper else ink
    val detail = if (isWhite) ink else paper
    drawing.body.forEach { drawStroke(it, shapes, paper, if (isWhite) INK_OUTLINE else OUTLINE) }
    if (isWhite) drawing.body.forEach { drawStroke(it, shapes, ink, INK_LINE) }
    drawing.body.forEach { drawStroke(it, shapes, if (it is AnimalStroke.Corners && it.isLight) paper else fill, 0f) }
    drawing.details.forEach { drawStroke(it, shapes, detail, 0f) }
}

private fun animalPaths(strokes: List<AnimalStroke>): Map<AnimalStroke, Path> = buildMap {
    strokes.forEach { stroke ->
        when (stroke) {
            is AnimalStroke.Curve -> put(stroke, PathParser().parsePathString(stroke.path).toPath())
            is AnimalStroke.Corners -> put(stroke, Path().apply {
                stroke.points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
                close()
            })
            is AnimalStroke.Line, is AnimalStroke.Oval, is AnimalStroke.Ring -> Unit
        }
    }
}

private fun DrawScope.drawStroke(stroke: AnimalStroke, shapes: Map<AnimalStroke, Path>, color: Color, grow: Float) {
    when (stroke) {
        is AnimalStroke.Line -> drawLine(color, Offset(stroke.x1, stroke.y1), Offset(stroke.x2, stroke.y2), stroke.width + 2 * grow, StrokeCap.Round)
        is AnimalStroke.Oval -> drawOval(
            color, Offset(stroke.x - stroke.radiusX - grow, stroke.y - stroke.radiusY - grow), Size(2 * (stroke.radiusX + grow), 2 * (stroke.radiusY + grow))
        )
        is AnimalStroke.Ring -> rotate(degrees = 5.7f, pivot = Offset(stroke.x, stroke.y)) {
            drawOval(color, Offset(stroke.x - stroke.radiusX, stroke.y - stroke.radiusY), Size(2 * stroke.radiusX, 2 * stroke.radiusY), style = Stroke(2.6f))
        }
        is AnimalStroke.Curve -> drawShape(shapes.getValue(stroke), color, 2f + 2 * grow)
        is AnimalStroke.Corners -> drawShape(shapes.getValue(stroke), color, 1f + 2 * grow)
    }
}

private fun DrawScope.drawShape(path: Path, color: Color, lineWidth: Float) {
    drawPath(path, color)
    drawPath(path, color, style = Stroke(lineWidth, join = StrokeJoin.Round))
}
