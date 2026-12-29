package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.zudon.app.domain.util.FlatPoint
import com.zudon.app.domain.util.PressFigure
import com.zudon.app.domain.util.PressMan
import com.zudon.app.domain.util.PressPicture
import com.zudon.app.domain.util.PressView
import com.zudon.app.domain.util.TurnedMan
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The numbers of docs/bendable_man (`drawTurned` in bend.js, `paint` in preview.html), in cm. */
private object PressSizes {
    const val BODY_EDGE = 2.4f
    const val BAR_EDGE = 1.8f
    const val FORCE_LINE = 1.3f
    const val FORCE_EDGE = 2.8f
    const val STRAIGHT_LINE = 0.8f
    const val WAY_LINE = 1.75f
    const val WAY_EDGE = 3.4f
    const val BAR_DOT = 2.6f
    const val FLOOR_DOT = 1.9f
    const val DOT_EDGE = 0.9f
}

private val BodyEdge = Stroke(PressSizes.BODY_EDGE, join = StrokeJoin.Round)
private val BarEdge = Stroke(PressSizes.BAR_EDGE, join = StrokeJoin.Round)
private val WayLine = Stroke(PressSizes.WAY_LINE, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val WayEdge = Stroke(PressSizes.WAY_EDGE, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val ForceDash = PathEffect.dashPathEffect(floatArrayOf(3.1f, 2.7f))
private val StraightDash = PathEffect.dashPathEffect(floatArrayOf(1.5f, 2f))

/** One picture of a man, ready to be painted. */
private class PressDrawn(val man: PressMan, val frame: Int, picture: PressPicture) {
    // Like the reference: holes stay open in the body and the bar, muscle lines that overlap don't make one.
    val body = Path().apply { fillType = PathFillType.EvenOdd }
    val lines = Path().apply { fillType = PathFillType.NonZero }
    val bar = Path().apply { fillType = PathFillType.EvenOdd }

    init {
        val drawn = man.figure.frameAt(frame)
        for (path in 0 until drawn.pathCount) {
            (if (drawn.isLine(path)) lines else body).addOutline(picture.man, drawn.firstPoint(path), drawn.firstPoint(path + 1))
        }
        for (path in 0 until drawn.barPathCount) bar.addOutline(picture.bar, drawn.firstBarPoint(path), drawn.firstBarPoint(path + 1))
    }
}

/**
 * The man of a press at the place of [clock], from 45 degrees. [view] = what has to fit; the same for several men makes them
 * comparable. [hasLines] = the red lines, only for a big picture. [isFramed] = inside `cutBox(clip = true)`, whose line covers the
 * edge. His points are worked out away from the main thread; until they are there, the picture before stays. Decoration: no
 * content description.
 */
@Composable
fun PressManPicture(
    man: PressMan, clock: RepClock, modifier: Modifier = Modifier, hasLines: Boolean = false, view: PressView = man.view, isFramed: Boolean = false
) {
    val colors = LocalManga.current
    val newest by rememberUpdatedState(man)
    var drawn by remember {
        val frame = Snapshot.withoutReadObservation { TurnedMan.frameAt(clock.progress, PressFigure.FRAMES) }
        mutableStateOf(man.readyPicture(frame)?.let { PressDrawn(man, frame, it) })
    }
    // One for good: with a new one for every place of a dragged slider he would never be finished.
    LaunchedEffect(clock) {
        snapshotFlow { newest to TurnedMan.frameAt(clock.progress, PressFigure.FRAMES) }.collect { (next, frame) ->
            if (drawn?.man !== next || drawn?.frame != frame) {
                drawn = withContext(Dispatchers.Default) { PressDrawn(next, frame, next.picture(frame)) }
            }
        }
    }
    Spacer(modifier.clipDrawing().drawWithCache {
        val painter = PressManPainter(colors)
        val room = if (isFramed) minOf(FrameRoom.toPx(), size.minDimension / 6) else 0f
        onDrawBehind { drawn?.let { painter.draw(this, it, view, room, hasLines) } }
    })
}

/** From back to front: the bench, the man, the bar and the red lines. */
private class PressManPainter(private val colors: MangaColors) {
    private var benchOf: PressFigure? = null
    private val bench = Path()
    private var wayOf: PressMan? = null
    private val way = Path()

    fun draw(scope: DrawScope, drawn: PressDrawn, view: PressView, room: Float, hasLines: Boolean) = with(scope) {
        val man = drawn.man
        val high = size.height - 2 * room
        val scale = view.scale(size.width - 2 * room, high)
        if (scale <= 0f) return@with
        prepare(man)
        withTransform({
            translate(size.width / 2, room + high * (1 - PressView.FLOOR_SHARE) + man.feetY * scale)
            scale(scale, -scale, pivot = Offset.Zero)
        }) {
            drawPath(bench, colors.machine)
            drawPath(drawn.body, colors.panel, style = BodyEdge)
            drawPath(drawn.body, colors.ink)
            drawPath(drawn.lines, colors.panel)
            drawPath(drawn.bar, colors.panel, style = BarEdge)
            drawPath(drawn.bar, colors.ink)
            if (hasLines) lines(man, drawn.frame)
        }
    }

    /** What is the same in all pictures of this man. */
    private fun prepare(man: PressMan) {
        if (benchOf !== man.figure) {
            benchOf = man.figure
            bench.rewind()
            bench.fillType = PathFillType.EvenOdd
            man.figure.bench.forEach { bench.addOutline(it, 0, it.size / 2) }
        }
        if (wayOf !== man) {
            wayOf = man
            way.rewind()
            man.way.forEachIndexed { index, (x, y) -> if (index == 0) way.moveTo(x, y) else way.lineTo(x, y) }
        }
    }

    private fun DrawScope.lines(man: PressMan, frame: Int) {
        val bar = man.barAt(frame).toOffset()
        val floor = man.floorAt(frame).toOffset()
        val (low, high) = man.straightUp
        dashed(colors.panel, bar, floor, PressSizes.FORCE_EDGE, ForceDash)
        dashed(colors.red, bar, floor, PressSizes.FORCE_LINE, ForceDash)
        dashed(colors.muted, low.toOffset(), high.toOffset(), PressSizes.STRAIGHT_LINE, StraightDash)
        drawPath(way, colors.panel, style = WayEdge)
        drawPath(way, colors.red, style = WayLine)
        dot(man.way[frame].toOffset(), PressSizes.BAR_DOT)
        dot(bar, PressSizes.BAR_DOT)
        dot(floor, PressSizes.FLOOR_DOT)
    }

    private fun DrawScope.dashed(color: Color, from: Offset, to: Offset, width: Float, dash: PathEffect) =
        drawLine(color, from, to, width, StrokeCap.Round, dash)

    private fun DrawScope.dot(at: Offset, radius: Float) {
        drawCircle(colors.panel, radius + PressSizes.DOT_EDGE, at)
        drawCircle(colors.red, radius, at)
    }
}

/** The points [first] until [end] of [points] (x, y, x, y, ...). */
private fun Path.addOutline(points: FloatArray, first: Int, end: Int) {
    if (end <= first) return
    moveTo(points[2 * first], points[2 * first + 1])
    for (point in first + 1 until end) lineTo(points[2 * point], points[2 * point + 1])
    close()
}

private fun FlatPoint.toOffset() = Offset(x, y)
