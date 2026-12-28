package com.zudon.app.presentation.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.zudon.app.domain.model.DrawingTone
import com.zudon.app.domain.model.ExerciseMotion
import com.zudon.app.domain.model.MotionKind
import com.zudon.app.domain.util.MotionMoment
import com.zudon.app.domain.util.MotionSizes
import com.zudon.app.domain.util.MotionSizes.VIEW
import com.zudon.app.domain.util.MotionSizes.chance
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val FULL_CIRCLE = 2 * PI.toFloat()

/**
 * A motion with its picture: [columns] frames of [MotionSizes.VIEW] in a row. Red = the man, green = his main
 * muscles, red and green together = his helping muscles, blue = the machine.
 */
class MotionScene(val motion: ExerciseMotion, val columns: Int, val picture: ImageBitmap)

/** Draws a moving panel into a square, as `frame()` in docs/moving_man/preview.html. The numbers are in [MotionSizes]. */
internal class MotionPainter(private val colors: MangaColors, typeface: Typeface?) {
    private val panel = Path().apply {
        MotionSizes.PANEL.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
        close()
    }
    private val wedges = Path()
    private val inkFilter = toneFilter(colors.ink, red = 1f, green = 1f, blue = 0f)
    private val edgeFilter = toneFilter(colors.panel, red = 1f, green = 1f, blue = 0f)
    private val helperFilter = toneFilter(colors.helper, red = 0f, green = 1f, blue = 0f)
    private val muscleFilter = toneFilter(colors.muscle, red = -1f, green = 1f, blue = 0f)
    private val machineFilter = toneFilter(colors.machine, red = 0f, green = 0f, blue = 1f)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textAlign = Paint.Align.CENTER
        strokeJoin = Paint.Join.ROUND
    }

    /** The still picture in the same panel. [man] = where he is at the start and at the finish together. */
    fun drawStill(scope: DrawScope, layers: List<DrawnLayer>, man: Rect?) = scope.inUnits {
        drawPath(panel, colors.panel)
        clipPath(panel) { speedLines(Offset(VIEW / 2, VIEW / 2), force = 0f, lines = 0) }
        val (machine, body) = layers.partition { it.tone == DrawingTone.MACHINE }
        val place = man?.takeIf { it.maxDimension > 0 } ?: Rect(-ART_WIDTH / 2, -ART_HEIGHT, ART_WIDTH / 2, 0f)
        val scale = MotionSizes.STILL_MAN / place.maxDimension
        fun DrawScope.paint(some: List<DrawnLayer>) = withTransform({
            translate(VIEW / 2, VIEW / 2)
            scale(scale, scale, pivot = Offset.Zero)
            translate(-place.center.x, -place.center.y)
        }) { paintLayers(some, colors) }
        clipPath(panel) { paint(machine) }
        drawPath(panel, colors.ink, style = Stroke(MotionSizes.FRAME_LINE))
        paint(body)
    }

    fun draw(scope: DrawScope, scene: MotionScene, moment: MotionMoment, hasWord: Boolean) = scope.inUnits {
        val motion = scene.motion
        val plates = motion.weights?.getOrNull(moment.frame)?.takeIf { it.size == 2 }
        val hit = moment.hitSeconds
        drawPath(panel, colors.panel)
        clipPath(panel) {
            val middle = if (plates == null) Offset(VIEW / 2, VIEW / 2)
            else Offset((plates[0][0] + plates[1][0]) / 4 + VIEW * 0.25f, (plates[0][1] + plates[1][1]) / 2 * 0.6f + VIEW * 0.2f)
            speedLines(middle, moment.force, moment.lines)
            if (plates != null && moment.isFast) streaks(motion, moment, plates)
            shaken(moment) { frame(scene, moment.frame, machineFilter) }
        }
        drawPath(panel, colors.ink, style = Stroke(MotionSizes.FRAME_LINE))
        if (plates != null && hit != null && hit < MotionSizes.SPLINTER_SECONDS && motion.kind == MotionKind.FLOOR) splinters(plates, hit)
        if (hasWord && hit != null) word(motion, hit)
        shaken(moment) {
            repeat(MotionSizes.EDGE_COPIES) { index ->
                val angle = index * FULL_CIRCLE / MotionSizes.EDGE_COPIES
                translate(cos(angle) * MotionSizes.EDGE, sin(angle) * MotionSizes.EDGE) { frame(scene, moment.frame, edgeFilter) }
            }
        }
        // A machine in front of him stays in front: his picture has holes there.
        clipPath(panel) { shaken(moment) { frame(scene, moment.frame, machineFilter) } }
        shaken(moment) {
            frame(scene, moment.frame, inkFilter)
            frame(scene, moment.frame, helperFilter)
            frame(scene, moment.frame, muscleFilter)
        }
    }

    private fun DrawScope.inUnits(block: DrawScope.() -> Unit) {
        val scale = min(size.width, size.height) / VIEW
        withTransform({ scale(scale, scale, pivot = Offset.Zero) }, block)
    }

    private fun DrawScope.frame(scene: MotionScene, frame: Int, filter: ColorFilter) {
        val side = VIEW.toInt()
        drawImage(
            scene.picture, srcOffset = IntOffset(frame % scene.columns * side, frame / scene.columns * side), srcSize = IntSize(side, side),
            dstOffset = IntOffset.Zero, dstSize = IntSize(side, side), colorFilter = filter, filterQuality = FilterQuality.Low
        )
    }

    /** Everything that shakes with the hit and gets a bit bigger. */
    private fun DrawScope.shaken(moment: MotionMoment, block: DrawScope.() -> Unit) {
        val hit = moment.hitSeconds ?: return block()
        val calmer = exp(-hit * 9)
        val zoom = 1 + moment.boom * MotionSizes.ZOOM
        withTransform({
            translate(
                sin(hit * 95) * MotionSizes.SHAKE_X * calmer - (zoom - 1) * VIEW / 2, cos(hit * 80) * MotionSizes.SHAKE_Y * calmer - (zoom - 1) * VIEW * 0.7f
            )
            scale(zoom, zoom, pivot = Offset.Zero)
        }, block)
    }

    private fun DrawScope.speedLines(middle: Offset, force: Float, lines: Int) {
        val seed = lines * 100
        wedges.rewind()
        repeat(MotionSizes.SPEED_LINES) { index ->
            val angle = (index + chance(index + seed) * 0.7f) / MotionSizes.SPEED_LINES * FULL_CIRCLE
            val start = (MotionSizes.LINES_START - force * MotionSizes.LINES_CLOSER) * (0.86f + chance(index * 3 + seed) * 0.42f)
            val width = 3.5f + chance(index * 7 + seed) * 9 * (1 + force)
            val direction = Offset(cos(angle), sin(angle))
            wedges.addWedge(middle + direction * start, middle + direction * MotionSizes.LINES_END, width * 1.6f)
        }
        drawPath(wedges, colors.ink)
    }

    private fun DrawScope.streaks(motion: ExerciseMotion, moment: MotionMoment, plates: List<List<Float>>) {
        val back = moment.direction * if (motion.kind == MotionKind.CYCLE) MotionSizes.STREAK_FRAMES_CYCLE else MotionSizes.STREAK_FRAMES
        val before = motion.weights?.getOrNull((moment.frame - back).coerceIn(0, motion.frames - 1)).orEmpty()
        wedges.rewind()
        plates.zip(before).forEachIndexed { index, (plate, old) ->
            val middle = Offset(plate[0], plate[1])
            val radius = plate[2]
            val way = Offset(old[0], old[1]) - middle
            val length = hypot(way.x, way.y)
            if (length < MotionSizes.STREAK_LEAST) return@forEachIndexed
            for (streak in -MotionSizes.STREAKS..MotionSizes.STREAKS) {
                val aside = Offset(-way.y, way.x) / length * (radius * streak / 3.4f * 0.8f)
                val reach = 1.15f + chance(streak + 9 + index * 5) * 0.9f
                wedges.addWedge(middle + aside + way * reach, middle + aside, radius * 0.075f)
            }
        }
        drawPath(wedges, colors.ink)
    }

    /** Under the plates when they land. */
    private fun DrawScope.splinters(plates: List<List<Float>>, hit: Float) {
        val open = 1 - (1 - min(1f, hit / 0.22f)).pow(3)
        val left = 1 - hit / MotionSizes.SPLINTER_SECONDS
        wedges.rewind()
        plates.forEachIndexed { index, (x, y, radius) ->
            repeat(MotionSizes.SPLINTERS) { splinter ->
                val angle = PI.toFloat() * (1 + (splinter + 0.5f) / MotionSizes.SPLINTERS) + (chance(splinter + index * 9) - 0.5f) * 0.2f
                val from = radius * (1.05f + open * 0.55f)
                val to = from + radius * (0.35f + chance(splinter + 3) * 0.6f) * left
                val floor = y + radius * 0.75f
                fun at(distance: Float) = Offset(x + cos(angle) * distance, floor + sin(angle) * distance * 0.55f)
                wedges.addWedge(at(to), at(from), MotionSizes.SPLINTER_WIDTH * left)
            }
        }
        drawPath(wedges, colors.ink)
    }

    private fun DrawScope.word(motion: ExerciseMotion, hit: Float) {
        val word = motion.word ?: return
        val (x, y) = motion.wordAt?.takeIf { it.size == 2 } ?: return
        val scale = if (hit < 0.09f) 1.7f - hit / 0.09f * 0.7f else 1f
        val alpha = if (hit > 0.7f) (1 - (hit - 0.7f) / 0.15f).coerceIn(0f, 1f) else 1f
        text.textSize = if (word.length > 2) MotionSizes.LONG_WORD_SIZE else MotionSizes.WORD_SIZE
        val middle = -(text.ascent() + text.descent()) / 2
        val tilt = if (x > VIEW / 2) MotionSizes.WORD_TILT else -MotionSizes.WORD_TILT
        withTransform({
            translate(x, y)
            rotate(Math.toDegrees(tilt.toDouble()).toFloat(), pivot = Offset.Zero)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            val canvas = drawContext.canvas.nativeCanvas
            fun write(color: Color, line: Float?) {
                text.style = if (line == null) Paint.Style.FILL else Paint.Style.STROKE
                text.strokeWidth = line ?: 0f
                text.color = color.copy(alpha = alpha).toArgb()
                canvas.drawText(word, 0f, middle, text)
            }
            write(colors.panel, MotionSizes.WORD_OUTER_LINE)
            write(colors.ink, MotionSizes.WORD_LINE)
            write(colors.redText, null)
        }
    }
}

/** From a point at [tip] to twice [half] at [end]. */
private fun Path.addWedge(tip: Offset, end: Offset, half: Float) {
    val way = end - tip
    val length = hypot(way.x, way.y).takeIf { it > 0 } ?: 1f
    val aside = Offset(-way.y, way.x) / length * half
    moveTo(tip.x, tip.y)
    lineTo(end.x + aside.x, end.y + aside.y)
    lineTo(end.x - aside.x, end.y - aside.y)
    close()
}

/** Paints everything in [color]; how much of it comes from the three channels of the picture, minus = takes away. */
private fun toneFilter(color: Color, red: Float, green: Float, blue: Float): ColorFilter {
    val full = 255 / MotionSizes.FULL_TONE
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0f, 0f, 0f, 0f, color.red * 255,
                0f, 0f, 0f, 0f, color.green * 255,
                0f, 0f, 0f, 0f, color.blue * 255,
                red * full, green * full, blue * full, 0f, 0f
            )
        )
    )
}
