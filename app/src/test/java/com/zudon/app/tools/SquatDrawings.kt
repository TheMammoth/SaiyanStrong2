package com.zudon.app.tools

import com.zudon.app.domain.model.DrawingLayer
import com.zudon.app.domain.model.DrawingSide
import com.zudon.app.domain.model.DrawingTone
import com.zudon.app.domain.model.ExerciseDrawing
import com.zudon.app.domain.util.Limb
import com.zudon.app.domain.util.ManHead
import com.zudon.app.domain.util.ManPart
import com.zudon.app.domain.util.MovingModel
import com.zudon.app.domain.util.SideMan
import com.zudon.app.domain.util.SideManSizes
import com.zudon.app.domain.util.SidePoint
import com.zudon.app.domain.util.movingModelOf
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Drawing units in one cm: he is as tall as the lifters of the other drawings. */
private const val SCALE = 1.08
private const val MIDDLE_X = -2.0

/** The still pictures of the exercises the man does, by the name of their drawing. */
fun squatDrawings(): Map<String, ExerciseDrawing> = mapOf(
    "squat" to drawingOf(checkNotNull(movingModelOf(1))), "box_squat" to drawingOf(checkNotNull(movingModelOf(116)))
)

/** Called by scripts/make_squat_drawings.py, with the file to write. */
fun main(arguments: Array<String>) = File(arguments[0]).writeText(Json.encodeToString(squatDrawings()))

private fun drawingOf(model: MovingModel): ExerciseDrawing {
    val manAt = checkNotNull(model.motion.manAt)
    fun layersAt(progress: Float) = layersOf(SideMan.partsOf(manAt(progress), model.boxUnder))
    return ExerciseDrawing(DrawingSide.FINISH, start = layersAt(0f), finish = layersAt(0.5f))
}

private fun layersOf(parts: List<ManPart>): List<DrawingLayer> {
    val layers = mutableListOf<DrawingLayer>()
    parts.forEach { part ->
        when (part) {
            is ManPart.Box -> layers += DrawingLayer(
                DrawingTone.MACHINE,
                listOf(part.left to 0.0, part.left to part.top, part.right to part.top, part.right to 0.0)
                    .joinToString("L", "M", "Z") { (x, y) -> SidePoint(x, y).text() }
            )
            is ManPart.Body -> layers += DrawingLayer(DrawingTone.BODY, part.limbs.joinToString("", transform = ::limbPath) + part.head?.let(::headPath).orEmpty())
            is ManPart.Plate -> layers += DrawingLayer(
                DrawingTone.BODY, circlePath(part.middle, SideManSizes.PLATE), rings = SideManSizes.PLATE_RINGS.map { circle(part.middle, it) }
            )
            // Light, on the hand: a layer of its own would get a line around it.
            is ManPart.BarEnd -> layers += layers.removeAt(layers.lastIndex).copy(dots = listOf(circle(part.middle, part.radius)))
        }
    }
    return layers
}

private fun limbPath(limb: Limb): String {
    val (from, first, to, second) = limb
    val length = hypot(to.x - from.x, to.y - from.y)
    if (length <= abs(first - second)) return if (first > second) circlePath(from, first) else circlePath(to, second)
    val along = atan2(to.y - from.y, to.x - from.x)
    val open = acos((first - second) / length)
    fun on(middle: SidePoint, radius: Double, angle: Double) = SidePoint(middle.x + radius * cos(angle), middle.y + radius * sin(angle)).text()
    fun arc(radius: Double, isLong: Boolean) = "A${number(radius * SCALE)} ${number(radius * SCALE)} 0 ${if (isLong) 1 else 0} 0 "
    return "M" + on(from, first, along + open) + arc(first, first > second) + on(from, first, along - open) +
        "L" + on(to, second, along - open) + arc(second, second > first) + on(to, second, along + open) + "Z"
}

private fun circlePath(middle: SidePoint, radius: Double) = eggPath(middle, radius, radius, 0.0)

private fun headPath(head: ManHead) = eggPath(head.middle, SideManSizes.HEAD_WIDE, SideManSizes.HEAD_HIGH, head.leanDeg)

/** The same way round as [limbPath], so parts that overlap stay filled. */
private fun eggPath(middle: SidePoint, wide: Double, high: Double, leanDeg: Double): String {
    val lean = Math.toRadians(leanDeg)
    val right = SidePoint(middle.x + wide * cos(lean), middle.y - wide * sin(lean)).text()
    val left = SidePoint(middle.x - wide * cos(lean), middle.y + wide * sin(lean)).text()
    val arc = "A${number(wide * SCALE)} ${number(high * SCALE)} ${number(leanDeg)} 1 0 "
    return "M$right$arc$left$arc${right}Z"
}

private fun circle(middle: SidePoint, radius: Double) = listOf(rounded((middle.x - MIDDLE_X) * SCALE), rounded(-middle.y * SCALE), rounded(radius * SCALE))

/** From cm to the units of the drawing: up is minus. */
private fun SidePoint.text() = "${number((x - MIDDLE_X) * SCALE)} ${number(-y * SCALE)}"

private fun rounded(value: Double) = number(value).toFloat()

private fun number(value: Double): String = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.').let { if (it == "-0") "0" else it }
