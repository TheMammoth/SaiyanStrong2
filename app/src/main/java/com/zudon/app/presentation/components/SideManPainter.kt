package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.Limb
import com.zudon.app.domain.util.ManPart
import com.zudon.app.domain.util.ManPose
import com.zudon.app.domain.util.MovingModel
import com.zudon.app.domain.util.SideMan
import com.zudon.app.domain.util.SideManSizes
import com.zudon.app.domain.util.SidePoint
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// The man of docs/side_man/preview.html. His shape is in `SideMan`, here are only the brush and the red lines.

private val FloorHeight = 13.dp
/** The middle of the picture, cm behind the ankle. */
private const val MIDDLE_X = -2f
/** The least width a picture needs, next to its height in cm. */
private const val LEAST_WIDTH = 0.6f
private val LEVER_DASH = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))

/**
 * The man doing [motion] at the place of [clock]. He stands on the bottom edge, on a panel. [hasLevers] = the red lines
 * from the bar to the floor, to the hip and to the knee. [viewCm] = cm in the height of the picture; the same for two
 * men makes them comparable. Decoration: no content description.
 */
@Composable
fun SideManPicture(
    motion: BodyMotion, clock: RepClock, modifier: Modifier = Modifier, hasLevers: Boolean = false, viewCm: Double = SideMan.viewHeightCm(motion)
) {
    val manAt = motion.manAt ?: return
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val painter = SideManPainter(colors)
        onDrawBehind {
            val pose = manAt(clock.progress)
            painter.draw(this, SideMan.partsOf(pose), viewCm, pose.takeIf { hasLevers }, hasFloor = true)
        }
    })
}

/** An exercise that moves on its page: the man on speed lines, without red. */
@Composable
internal fun MovingLift(model: MovingModel, modifier: Modifier = Modifier) {
    val manAt = model.motion.manAt ?: return
    val clock = rememberRepClock(model.stillProgress)
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val painter = SideManPainter(colors)
        val lines = speedLinesPath(size)
        val viewCm = SideMan.viewHeightCm(model.motion, SideManSizes.VIEW_ON_EXERCISE_PAGE)
        onDrawBehind {
            drawRect(colors.panel)
            drawPath(lines, colors.ink)
            painter.draw(this, SideMan.partsOf(manAt(clock.progress), model.boxUnder), viewCm)
        }
    })
}

/** Draws in cm, up is plus. */
internal class SideManPainter(private val colors: MangaColors) {
    private val path = Path()

    fun draw(scope: DrawScope, parts: List<ManPart>, viewCm: Double, levers: ManPose? = null, hasFloor: Boolean = false) = with(scope) {
        val view = viewCm.toFloat()
        val scale = minOf(size.height / view, size.width / (view * LEAST_WIDTH))
        if (scale <= 0f) return@with
        val floorY = size.height - FloorHeight.toPx()
        withTransform({
            translate(size.width / 2 - MIDDLE_X * scale, floorY)
            scale(scale, -scale, pivot = Offset.Zero)
        }) {
            val half = size.width / 2 / scale + 5
            if (hasFloor) drawRect(colors.ink, Offset(MIDDLE_X - half, -2.6f), Size(2 * half, 2.6f))
            parts.forEach { part(it) }
            levers?.let { levers(it) }
        }
    }

    private fun DrawScope.part(part: ManPart) = when (part) {
        is ManPart.Box -> drawRect(colors.machine, Offset(part.left.toFloat(), 0f), Size((part.right - part.left).toFloat(), part.top.toFloat()))
        is ManPart.Body -> {
            body(part, SideManSizes.GAP.toFloat(), colors.panel)
            body(part, 0f, colors.ink)
        }
        is ManPart.Plate -> {
            val middle = part.middle.toOffset()
            val radius = SideManSizes.PLATE.toFloat()
            drawCircle(colors.panel, radius + 1.7f, middle)
            drawCircle(colors.ink, radius, middle)
            SideManSizes.PLATE_RINGS.forEach { drawCircle(colors.panel, it.toFloat(), middle, style = Stroke(SideManSizes.RING_LINE.toFloat())) }
        }
        is ManPart.BarEnd -> {
            drawCircle(colors.panel, part.radius.toFloat(), part.middle.toOffset())
            drawCircle(colors.ink, 1.4f, part.middle.toOffset())
        }
    }

    /** All limbs in one shape, [grow] cm bigger on every side: first in the colour of the panel, then in ink. */
    private fun DrawScope.body(body: ManPart.Body, grow: Float, color: Color) {
        path.rewind()
        body.limbs.forEach { path.addLimb(it, grow) }
        drawPath(path, color)
        body.head?.let { head ->
            val middle = head.middle.toOffset()
            val wide = SideManSizes.HEAD_WIDE.toFloat() + grow
            val high = SideManSizes.HEAD_HIGH.toFloat() + grow
            rotate(-head.leanDeg.toFloat(), middle) { drawOval(color, Offset(middle.x - wide, middle.y - high), Size(2 * wide, 2 * high)) }
        }
    }

    private fun DrawScope.levers(pose: ManPose) {
        val barX = pose.bar.x.toFloat()
        for (joint in listOf(pose.hip.toOffset(), pose.knee.toOffset())) {
            if (abs(joint.x - barX) > 2.5f) {
                drawLine(FullColour.White, joint, Offset(barX, joint.y), 6.4f)
                drawLine(colors.red, joint, Offset(barX, joint.y), 3.4f)
            }
            leverPoint(joint, 4.6f, 2f)
        }
        val bar = pose.bar.toOffset()
        drawLine(FullColour.White, bar, Offset(barX, 0f), 4.6f)
        drawLine(colors.red, bar, Offset(barX, 0f), 2.4f, pathEffect = LEVER_DASH)
        leverPoint(bar, 3.8f, 1.8f)
    }

    private fun DrawScope.leverPoint(at: Offset, radius: Float, line: Float) {
        drawCircle(colors.red, radius, at)
        drawCircle(FullColour.White, radius, at, style = Stroke(line))
    }
}

private fun SidePoint.toOffset() = Offset(x.toFloat(), y.toFloat())

private fun circleBox(middle: Offset, radius: Float) = Rect(middle, radius)

/** Two circles and the straight lines that touch both. Always the same way round, so parts that overlap stay filled. */
private fun Path.addLimb(limb: Limb, grow: Float) {
    val from = limb.from.toOffset()
    val to = limb.to.toOffset()
    val first = limb.fromRadius.toFloat() + grow
    val second = limb.toRadius.toFloat() + grow
    val length = hypot(to.x - from.x, to.y - from.y)
    if (length <= abs(first - second)) {
        val box = if (first > second) circleBox(from, first) else circleBox(to, second)
        arcTo(box, 0f, 180f, forceMoveTo = true)
        arcTo(box, 180f, 180f, forceMoveTo = false)
        close()
        return
    }
    val along = atan2(to.y - from.y, to.x - from.x)
    val open = acos((first - second) / length)
    moveTo(from.x + first * cos(along + open), from.y + first * sin(along + open))
    arcTo(circleBox(from, first), degrees(along + open), 360f - 2 * degrees(open), forceMoveTo = false)
    arcTo(circleBox(to, second), degrees(along - open), 2 * degrees(open), forceMoveTo = false)
    close()
}

private fun degrees(radians: Float) = Math.toDegrees(radians.toDouble()).toFloat()
