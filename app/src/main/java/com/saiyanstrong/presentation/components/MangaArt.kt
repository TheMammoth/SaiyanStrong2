package com.saiyanstrong.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// Drawn art. The seeds are fixed, so a drawing never flickers. Never put text straight on dots or lines.

/** Rows of dots, every second row shifted by half a step. */
internal fun halftonePath(size: Size, step: Float, radius: Float) = Path().apply {
    if (step <= 0f) return@apply
    var y = step / 2f
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) step / 2f else step
        while (x < size.width) {
            addOval(Rect(Offset(x, y), radius))
            x += step
        }
        y += step / 2f
        row++
    }
}

/** Thin wedges from the edge towards the middle. */
internal fun speedLinesPath(size: Size, lines: Int = 72, seed: Int = 7) = Path().apply {
    val random = Random(seed)
    val center = Offset(size.width / 2f, size.height / 2f)
    val outer = hypot(size.width, size.height) / 2f * 1.05f
    repeat(lines) { i ->
        val angle = 2.0 * PI * (i + random.nextDouble(-0.3, 0.3)) / lines
        val half = PI / lines * random.nextDouble(0.25, 0.8)
        val inner = outer * random.nextDouble(0.42, 0.68).toFloat()
        fun at(a: Double, r: Float) = Offset(center.x + (cos(a) * r).toFloat(), center.y + (sin(a) * r).toFloat())
        val left = at(angle - half, outer)
        val right = at(angle + half, outer)
        val tip = at(angle, inner)
        moveTo(left.x, left.y)
        lineTo(right.x, right.y)
        lineTo(tip.x, tip.y)
        close()
    }
}

/** A star with uneven points that fills [size], [inset] px smaller on every side. */
internal fun burstPath(size: Size, inset: Float = 0f, points: Int = 18, seed: Int = 3) = Path().apply {
    val random = Random(seed)
    val rx = size.width / 2f - inset
    val ry = size.height / 2f - inset
    repeat(points * 2) { i ->
        val reach = if (i % 2 == 0) random.nextDouble(0.86, 1.0) else random.nextDouble(0.66, 0.74)
        val angle = PI * i / points - PI / 2
        val x = size.width / 2f + (cos(angle) * reach * rx).toFloat()
        val y = size.height / 2f + (sin(angle) * reach * ry).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Cuts a drawing off at its edge. Not `clipToBounds`: that is a graphics layer, and those stay empty in a share card (`HiddenShareCard`). */
internal fun Modifier.clipDrawing(): Modifier = drawWithContent { clipRect { this@drawWithContent.drawContent() } }

@Composable
fun Halftone(modifier: Modifier = Modifier, color: Color = LocalManga.current.ink) {
    Spacer(modifier.clipDrawing().drawWithCache {
        val dots = halftonePath(size, 8.dp.toPx(), 1.2.dp.toPx())
        onDrawBehind { drawPath(dots, color) }
    })
}

@Composable
fun SpeedLines(modifier: Modifier = Modifier, color: Color = LocalManga.current.ink) {
    Spacer(modifier.clipDrawing().drawWithCache {
        val lines = speedLinesPath(size)
        onDrawBehind { drawPath(lines, color) }
    })
}

/** Only for a PR, the Power Level and the end of the rest timer. [padding] = the room the points need around the content. */
@Composable
fun Burst(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(horizontal = 56.dp, vertical = 36.dp), content: @Composable BoxScope.() -> Unit) {
    val colors = LocalManga.current
    Box(
        modifier.drawWithCache {
            val line = 4.dp.toPx()
            val star = burstPath(size, inset = line)
            onDrawBehind {
                drawPath(star, colors.panel)
                drawPath(star, colors.ink, style = Stroke(line, join = StrokeJoin.Miter))
            }
        }.padding(padding),
        contentAlignment = Alignment.Center, content = content
    )
}

/** Only for a tip or good news. */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Text(
        text, style = SaiyanType.Body, color = colors.ink,
        modifier = modifier.drawWithCache {
            val line = 3.dp.toPx()
            val tail = 20.dp.toPx()
            val body = Rect(line / 2f, line / 2f, size.width - line / 2f, size.height - tail)
            val corner = min(14.dp.toPx(), body.height / 2f)
            val box = Path().apply { addRoundRect(RoundRect(body, CornerRadius(corner))) }
            val point = Path().apply {
                moveTo(size.width * 0.40f, body.bottom - line)
                lineTo(size.width * 0.27f, size.height - line)
                lineTo(size.width * 0.60f, body.bottom - line)
                close()
            }
            val bubble = Path().apply { op(box, point, PathOperation.Union) }
            onDrawBehind {
                drawPath(bubble, colors.panel)
                drawPath(bubble, colors.ink, style = Stroke(line, join = StrokeJoin.Round))
            }
        }.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 34.dp)
    )
}
