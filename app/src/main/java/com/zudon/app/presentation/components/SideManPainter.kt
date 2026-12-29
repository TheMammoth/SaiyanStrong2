package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.ManBones
import com.zudon.app.domain.util.ManFigure
import com.zudon.app.domain.util.ManPose
import com.zudon.app.domain.util.ManShape
import com.zudon.app.domain.util.SideMan
import com.zudon.app.domain.util.SideManSizes
import com.zudon.app.domain.util.SidePoint
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

// The muscle man of docs/side_man_v2_spec.md. His shape is in side_man.json, `ManShape` moves it, here are only the brush and
// the red lines.

/** The man, the same for all pictures. Read when the first picture asks for him; null = still loading, or the file is broken. */
val LocalManFigure = staticCompositionLocalOf<StateFlow<ManFigure?>> { MutableStateFlow(null) }

private val FloorHeight = 13.dp
/** The middle of the picture, cm behind the ankle. */
private const val MIDDLE_X = -2f
/** The least width a picture needs, next to its height in cm. */
private const val LEAST_WIDTH = 0.6f
private val LEVER_DASH = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
private val GapLine = Stroke(SideManSizes.GAP_LINE.toFloat(), cap = StrokeCap.Round, join = StrokeJoin.Round)
private val RingLine = Stroke(SideManSizes.RING_LINE.toFloat())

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
    val figure by LocalManFigure.current.collectAsStateWithLifecycle()
    Spacer(modifier.clipDrawing().drawWithCache {
        val painter = SideManPainter(colors, figure)
        onDrawBehind { painter.draw(this, manAt(clock.progress), viewCm, hasLevers) }
    })
}

/** Draws in cm, up is plus. Without a [figure] only the floor. Its paths and points are used again for every frame. */
internal class SideManPainter(private val colors: MangaColors, private val figure: ManFigure?) {
    private val bones = ManBones()
    private val points = FloatArray(2 * (figure?.mostPoints ?: 0))
    private val body = Path()
    private val gap = Path()
    private val lines = Path()

    fun draw(scope: DrawScope, pose: ManPose, viewCm: Double, hasLevers: Boolean) = with(scope) {
        val view = viewCm.toFloat()
        val scale = minOf(size.height / view, size.width / (view * LEAST_WIDTH))
        if (scale <= 0f) return@with
        val floorY = size.height - minOf(FloorHeight.toPx(), size.height * SideManSizes.FLOOR_SHARE.toFloat())
        withTransform({
            translate(size.width / 2 - MIDDLE_X * scale, floorY)
            scale(scale, -scale, pivot = Offset.Zero)
        }) {
            val half = size.width / 2 / scale + 5
            drawRect(colors.ink, Offset(MIDDLE_X - half, -2.6f), Size(2 * half, 2.6f))
            figure?.let {
                man(it, pose)
                if (hasLevers) levers(pose)
            }
        }
    }

    /** From back to front. */
    private fun DrawScope.man(figure: ManFigure, pose: ManPose) {
        bones.put(pose, ManBones.FAR_KNEE_BACK, ManBones.FAR_ANKLE_BACK)
        part(figure.leg)
        bones.put(pose)
        if (pose.isBarOnBack) {
            plate(pose.bar)
            part(figure.trunkSquat)
            part(figure.leg, isOpenAtHip = true)
            part(figure.upperArm)
            part(figure.forearm)
        } else {
            part(figure.trunkDeadlift)
            part(figure.leg, isOpenAtHip = true)
            part(figure.armDeadlift)
            plate(pose.bar)
        }
        val bar = pose.bar.toOffset()
        drawCircle(colors.panel, SideManSizes.BAR_END.toFloat(), bar)
        drawCircle(colors.ink, SideManSizes.BAR_END_INK.toFloat(), bar)
    }

    /** The gap around it, the body in ink, and the muscle lines. [isOpenAtHip] = no gap where the leg goes into the trunk. */
    private fun DrawScope.part(shape: ManShape, isOpenAtHip: Boolean = false) {
        shape.move(bones, points)
        body.rewind()
        gap.rewind()
        lines.rewind()
        // He folds at the hip: with EvenOdd there would be holes.
        body.fillType = PathFillType.NonZero
        lines.fillType = PathFillType.NonZero
        for (path in 0 until shape.pathCount) {
            val first = shape.firstPoint(path)
            val end = shape.firstPoint(path + 1)
            if (shape.isBody(path)) {
                body.addClosed(first, end)
                if (isOpenAtHip) gap.addOpen(shape, first, end)
            } else {
                lines.addClosed(first, end)
            }
        }
        drawPath(if (isOpenAtHip) gap else body, colors.panel, style = GapLine)
        drawPath(body, colors.ink)
        drawPath(lines, colors.panel)
    }

    private fun Path.addClosed(first: Int, end: Int) {
        moveTo(points[2 * first], points[2 * first + 1])
        for (point in first + 1 until end) lineTo(points[2 * point], points[2 * point + 1])
        close()
    }

    /** Only the pieces that end in a point of the leg. */
    private fun Path.addOpen(shape: ManShape, first: Int, end: Int) {
        var before = end - 1
        var isDrawing = false
        for (point in first until end) {
            if (shape.isOnBack(point)) {
                isDrawing = false
            } else {
                if (!isDrawing) moveTo(points[2 * before], points[2 * before + 1])
                lineTo(points[2 * point], points[2 * point + 1])
                isDrawing = true
            }
            before = point
        }
    }

    private fun DrawScope.plate(bar: SidePoint) {
        val middle = bar.toOffset()
        val radius = SideManSizes.PLATE.toFloat()
        drawCircle(colors.panel, radius + 1.7f, middle)
        drawCircle(colors.ink, radius, middle)
        for (ring in SideManSizes.PLATE_RINGS.indices) drawCircle(colors.panel, SideManSizes.PLATE_RINGS[ring].toFloat(), middle, style = RingLine)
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
