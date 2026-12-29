package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.zudon.app.domain.util.TurnedMan
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors

/** The numbers of docs/turned_man_spec.md, in px of a frame. */
private object TurnedSizes {
    const val EDGE = 3f
    const val FORCE_LINE = 3.4f
    const val FORCE_EDGE = 7.4f
    const val STRAIGHT_LINE = 2f
    const val WAY_LINE = 4.6f
    const val WAY_EDGE = 9f
    const val BAR_DOT = 7f
    const val FLOOR_DOT = 5f
    const val DOT_EDGE = 2f
}

private val ForceDash = PathEffect.dashPathEffect(floatArrayOf(8f, 7f))
private val StraightDash = PathEffect.dashPathEffect(floatArrayOf(4f, 5f))
private val WayLine = Stroke(TurnedSizes.WAY_LINE, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val WayEdge = Stroke(TurnedSizes.WAY_EDGE, cap = StrokeCap.Round, join = StrokeJoin.Round)

/**
 * The man from 45 degrees at the place of [clock], in the biggest square that fits, in the middle, whole inside a frame.
 * [scene] null = still loading, or broken: nothing is drawn. Decoration: no content description.
 */
@Composable
fun TurnedManPicture(scene: TurnedScene?, clock: RepClock, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val painter = scene?.let { TurnedManPainter(colors, it) }
        val room = minOf(FrameRoom.toPx(), size.minDimension / 6)
        onDrawBehind { painter?.draw(this, clock.progress, room) }
    })
}

/** From back to front: the machine, the man, and the red lines. Reference: scripts/side_man/draw_turned.py. */
private class TurnedManPainter(private val colors: MangaColors, private val scene: TurnedScene) {
    private val machineFilter = toneFilter(colors.machine, red = 0f, green = 0f, blue = 1f)
    private val edgeFilter = toneFilter(colors.panel, red = 1f, green = 0f, blue = 0f)
    private val inkFilter = toneFilter(colors.ink, red = 1f, green = 0f, blue = 0f)
    private val moments = scene.lift.points.map { places -> places.map(::offsetOf) }
    private val straight = scene.lift.straight.map(::offsetOf)

    /** The near end of the bar through all frames. */
    private val way = Path().apply {
        moments.forEachIndexed { index, (_, _, end) -> if (index == 0) moveTo(end.x, end.y) else lineTo(end.x, end.y) }
    }

    fun draw(scope: DrawScope, progress: Float, room: Float) = with(scope) {
        val side = size.minDimension - 2 * room
        if (side <= 0f) return@with
        val scale = side / scene.sheet.side
        val frame = TurnedMan.frameAt(progress, moments.size)
        withTransform({
            translate((size.width - side) / 2, (size.height - side) / 2)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            drawFrame(scene.sheet, frame, machineFilter)
            drawFrameEdge(scene.sheet, frame, edgeFilter, TurnedSizes.EDGE)
            drawFrame(scene.sheet, frame, inkFilter)
            lines(moments[frame])
        }
    }

    private fun DrawScope.lines(moment: List<Offset>) {
        val (bar, floor, end) = moment
        dashed(colors.panel, bar, floor, TurnedSizes.FORCE_EDGE, ForceDash)
        dashed(colors.red, bar, floor, TurnedSizes.FORCE_LINE, ForceDash)
        dashed(colors.muted, straight[0], straight[1], TurnedSizes.STRAIGHT_LINE, StraightDash)
        drawPath(way, colors.panel, style = WayEdge)
        drawPath(way, colors.red, style = WayLine)
        dot(end, TurnedSizes.BAR_DOT)
        dot(bar, TurnedSizes.BAR_DOT)
        dot(floor, TurnedSizes.FLOOR_DOT)
    }

    private fun DrawScope.dashed(color: Color, from: Offset, to: Offset, width: Float, dash: PathEffect) =
        drawLine(color, from, to, width, StrokeCap.Round, dash)

    private fun DrawScope.dot(at: Offset, radius: Float) {
        drawCircle(colors.panel, radius + TurnedSizes.DOT_EDGE, at)
        drawCircle(colors.red, radius, at)
    }
}

private fun offsetOf(place: List<Float>) = Offset(place[0], place[1])
