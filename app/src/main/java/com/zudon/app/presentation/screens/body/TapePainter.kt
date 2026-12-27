package com.zudon.app.presentation.screens.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.zudon.app.presentation.components.HeroStroke
import com.zudon.app.presentation.components.drawStroke
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// How the places of `TapePlaces.kt` are drawn and move: docs/fixes/preview.html, with its numbers.

internal const val TAPE_ROUND_SECONDS = 4.6f
/** A moment with the tape fully out, in every drawing. */
internal const val TAPE_STILL_SECONDS = 3f
/** Width of the preview's pictures next to their height. */
private const val PICTURE_RATIO = 1 / 0.72f

/** 0 before [start], 1 after [start] + [length], soft in between. */
private fun eased(seconds: Float, start: Float, length: Float): Float {
    val share = ((seconds - start) / length).coerceIn(0f, 1f)
    return share * share * (3 - 2 * share)
}

/** [length] units from [from]; [angle] from straight up. */
private fun reach(from: Offset, length: Float, angle: Float) = Offset(from.x + sin(angle) * length, from.y - cos(angle) * length)

private class SideFigure(pose: SidePose) {
    val ankle = Offset(0f, -9f)
    val knee = reach(ankle, 39f, pose.shin)
    val hip = reach(knee, 44f, pose.thigh)
    val shoulder = reach(hip, 56f, pose.back)
    private val elbow = reach(shoulder, 31f, pose.upperArm)
    private val wrist = reach(elbow, 27f, pose.forearm)
    private val head = reach(shoulder, 30f, pose.back * 0.6f)
    private val fist = reach(wrist, 5f, pose.forearm)
    /** What he holds a weight with. */
    val hand = reach(wrist, 6f, pose.forearm)

    val body = listOf(
        line(ankle, knee, 15f), HeroStroke.Line(-5f, -4f, 19f, -3f, 9f), line(knee, hip, 23f), line(hip, shoulder, 31f), line(shoulder, head, 13f),
        HeroStroke.Oval(head.x, head.y, 13f, 15f)
    )
    val arm = listOf(line(shoulder, elbow, 16f), line(elbow, wrist, 11f), HeroStroke.Oval(fist.x, fist.y, 6.5f, 6.5f))
}

private fun line(from: Offset, to: Offset, width: Float) = HeroStroke.Line(from.x, from.y, to.x, to.y, width)

/** One moment of a drawing. [room] = px on every side that a hand-cut frame may cover. */
internal class TapePainter(
    private val place: TapePlace, private val colors: MangaColors, private val shapes: Map<HeroStroke.Shape, Path>, private val room: Float
) {
    private val dashes = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))

    fun draw(scope: DrawScope, seconds: Float) = with(scope) {
        val view = place.view
        val scale = minOf((size.height - 2 * room) / view.height, (size.width - 2 * room) / (view.height * PICTURE_RATIO))
        if (scale <= 0f) return@with
        drawRect(colors.panel)
        val half = size.width / 2 / scale + 5
        withTransform({
            translate(size.width / 2 - view.x * scale, size.height / 2 - view.y * scale)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            val moment = seconds % TAPE_ROUND_SECONDS
            when (val mark = place.mark) {
                is TapeMark.FromFloor -> fromFloor(mark, view.x - half, view.x + half, moment, seconds)
                is TapeMark.AlongArm -> alongArm(mark, view.x - half, view.x + half, moment, seconds)
                is TapeMark.SquatDepth -> squat(view.x - half, view.x + half, moment) { figure, out ->
                    if (out > 0f) {
                        dash(Offset(mark.tapeX - 4, figure.hip.y), figure.hip)
                        tape(Offset(mark.tapeX, 0f), Offset(mark.tapeX, figure.hip.y), out, 8f)
                    }
                    dot(figure.hip, seconds)
                }
                is TapeMark.KneeTravel -> squat(view.x - half, view.x + half, moment) { figure, out ->
                    if (out > 0f) {
                        dash(figure.knee, Offset(figure.knee.x, 2f))
                        dash(figure.ankle, Offset(figure.ankle.x, 2f))
                        tape(Offset(figure.ankle.x, mark.tapeY), Offset(figure.knee.x, mark.tapeY), out, 7f)
                    }
                    dot(figure.ankle, seconds)
                    dot(figure.knee, seconds)
                }
                is TapeMark.CalfRange -> calfRange(mark, view.x - half, view.x + half, moment, seconds)
                is TapeMark.FootLever -> footLever(mark, view.x - half, view.x + half, moment, seconds)
                is TapeMark.CurlRange -> curlRange(mark, view.x - half, view.x + half, moment, seconds)
            }
        }
    }

    private fun DrawScope.fromFloor(mark: TapeMark.FromFloor, left: Float, right: Float, moment: Float, seconds: Float) {
        floor(left, right)
        figure(FrontFigure)
        if (moment > 1.7f) dash(mark.point, Offset(mark.tapeX + 8, mark.point.y))
        if (moment < 4.3f) tape(Offset(mark.tapeX, 0f), Offset(mark.tapeX, mark.point.y), eased(moment, 1f, 1.1f), 9f)
        dot(mark.point, seconds)
    }

    private fun DrawScope.alongArm(mark: TapeMark.AlongArm, left: Float, right: Float, moment: Float, seconds: Float) {
        val aside = Offset(11f, -3f)
        floor(left, right)
        figure(FrontFigure)
        for (point in listOf(mark.from, mark.to)) dash(point, point + aside + Offset(3f, 0f))
        if (moment < 4.3f) tape(mark.from + aside, mark.to + aside, eased(moment, 1f, 1.1f), 5f)
        dot(mark.from, seconds, 0.65f)
        dot(mark.to, seconds, 0.65f)
    }

    /** He goes down, then [measure] gets how far the tape is out. */
    private fun DrawScope.squat(left: Float, right: Float, moment: Float, measure: DrawScope.(SideFigure, Float) -> Unit) {
        val down = eased(moment, 0.2f, 1.1f) - eased(moment, 4f, 0.6f)
        val figure = SideFigure(BeforeSquat.towards(SquatBottom, down))
        floor(left, right)
        figure(figure.body)
        figure(figure.arm, grow = 2.4f)
        val bar = figure.shoulder + Offset(-7f, -6f)
        drawCircle(colors.panel, 6f, bar)
        drawCircle(colors.ink, 6f, bar, style = Stroke(2.4f))
        measure(figure, if (moment < 4f) eased(moment, 1.6f, 0.9f) else 0f)
    }

    private fun DrawScope.calfRange(mark: TapeMark.CalfRange, left: Float, right: Float, moment: Float, seconds: Float) {
        val up = eased(moment, 0.6f, 1.1f) - eased(moment, 3.9f, 0.6f)
        val heelY = mix(mark.lowY, mark.highY, up)
        // The floor, and the step under the ball of the foot.
        drawRect(colors.ink, Offset(left, 27f), Size(right - left, 3f))
        drawRect(colors.ink, Offset(6f, 0f), Size(right - 6f, 30f))
        val ball = Offset(12f, -4f)
        val heel = Offset(-17f, heelY - 2)
        val ankle = Offset(-9f, heelY - 13)
        val knee = Offset(-3f, heelY - 58)
        figure(
            listOf(
                line(ankle, knee, 16f), line(knee, knee + Offset(2f, -40f), 23f), line(heel, ankle, 11f), line(ankle, ball, 11f), line(heel, ball, 9f),
                line(ball, Offset(23f, -4f), 8f)
            )
        )
        dash(Offset(mark.tapeX - 6, mark.lowY + 3), Offset(-17f, mark.lowY + 3))
        if (up > 0.6f || moment > 1.7f) dash(Offset(mark.tapeX - 6, mark.highY + 3), Offset(-17f, mark.highY + 3))
        if (moment < 3.9f) tape(Offset(mark.tapeX, mark.lowY + 3), Offset(mark.tapeX, mark.highY + 3), eased(moment, 1.7f, 0.9f), 6f)
        dot(Offset(-22f, heelY + 1), seconds, 0.7f)
    }

    private fun DrawScope.footLever(mark: TapeMark.FootLever, left: Float, right: Float, moment: Float, seconds: Float) {
        floor(left, right)
        figure(FootFigure)
        dash(Offset(mark.heelX, -20f), Offset(mark.heelX, 6f))
        dash(Offset(mark.toeX, -10f), Offset(mark.toeX, 6f))
        tape(Offset(mark.heelX, mark.tapeY), Offset(mark.toeX, mark.tapeY), eased(moment, 1f, 1.1f), 5f)
        dot(Offset(mark.toeX, -7f), seconds, 0.5f)
    }

    private fun DrawScope.curlRange(mark: TapeMark.CurlRange, left: Float, right: Float, moment: Float, seconds: Float) {
        val bent = eased(moment, 0.6f, 1.1f) - eased(moment, 4f, 0.6f)
        val figure = SideFigure(ArmHanging.towards(ArmBent, bent))
        val lowY = SideFigure(ArmHanging).hand.y
        val highY = SideFigure(ArmBent).hand.y
        floor(left, right)
        figure(figure.body)
        figure(figure.arm + HeroStroke.Oval(figure.hand.x, figure.hand.y, 10f, 10f))
        dash(Offset(4f, lowY), Offset(mark.tapeX + 6, lowY))
        if (moment > 1.6f) dash(Offset(18f, highY), Offset(mark.tapeX + 6, highY))
        if (moment < 4f) tape(Offset(mark.tapeX, lowY), Offset(mark.tapeX, highY), eased(moment, 1.7f, 0.9f), 8f)
        dot(figure.hand, seconds)
    }

    private fun DrawScope.floor(left: Float, right: Float) = drawRect(colors.ink, Offset(left, 0f), Size(right - left, 3f))

    /** First wider in the colour of the paper, then in ink: parts drawn later stand out from the ones behind them. */
    private fun DrawScope.figure(strokes: List<HeroStroke>, grow: Float = 3f) {
        strokes.forEach { drawStroke(it, shapes, colors.panel, grow) }
        strokes.forEach { drawStroke(it, shapes, colors.ink, 0f) }
    }

    private fun DrawScope.dash(from: Offset, to: Offset) = drawLine(colors.red, from, to, strokeWidth = 1.8f, pathEffect = dashes)

    /** The spot of the body, with a small pulse. */
    private fun DrawScope.dot(at: Offset, seconds: Float, size: Float = 1f) {
        val radius = (4.6f + sin(seconds * 5) * 0.8f) * size
        drawCircle(colors.red, radius, at)
        drawCircle(colors.onRed, radius, at, style = Stroke(2 * size))
    }

    /** A red band with marks; [out] = how much of the way it has come, 0 to 1. */
    private fun DrawScope.tape(from: Offset, to: Offset, out: Float, width: Float) {
        val length = (to - from).getDistance() * out
        if (length < 1f) return
        val degrees = Math.toDegrees(atan2(to.y - from.y, to.x - from.x).toDouble()).toFloat()
        withTransform({
            translate(from.x, from.y)
            rotate(degrees, pivot = Offset.Zero)
        }) {
            fun band(color: Color, x: Float, wide: Float, high: Float) = drawRect(color, Offset(x, -high / 2), Size(wide, high))
            band(colors.onRed, -1.5f, length + 3, width + 3)
            band(colors.red, 0f, length, width)
            var x = 5f
            var index = 1
            while (x < length - 1) {
                val mark = width * if (index % 2 == 1) 0.36f else 0.62f
                drawLine(colors.onRed, Offset(x, -width / 2), Offset(x, -width / 2 + mark), strokeWidth = 1.1f)
                x += 5f
                index++
            }
            // The metal end.
            band(colors.onRed, length - 1.5f, 3f, width + 6)
            band(colors.red, length - 0.7f, 1.6f, width + 4.8f)
        }
    }
}
