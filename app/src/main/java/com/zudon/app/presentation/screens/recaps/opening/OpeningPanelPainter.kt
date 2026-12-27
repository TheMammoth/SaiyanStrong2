package com.zudon.app.presentation.screens.recaps.opening

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.zudon.app.domain.model.DrawingSide
import com.zudon.app.domain.model.DrawingTone
import com.zudon.app.domain.model.OpeningCrop
import com.zudon.app.domain.model.OpeningPanel
import com.zudon.app.domain.model.PanelContent
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.SeededRandom
import com.zudon.app.presentation.components.ART_HEIGHT
import com.zudon.app.presentation.components.ART_WIDTH
import com.zudon.app.presentation.components.DrawnLayer
import com.zudon.app.presentation.components.ExerciseArtBook
import com.zudon.app.presentation.components.drawHero
import com.zudon.app.presentation.components.shapePaths
import com.zudon.app.presentation.components.strokesOf
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.MangaColors
import com.zudon.app.presentation.theme.MangaDay
import com.zudon.app.util.WeightFormatter
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Makes one panel into a picture: a crooked frame, speed lines, and a lifter or words. Use one per thread. */
internal class OpeningPanelPainter(
    private val layout: OpeningLayout, private val colors: MangaColors, private val typeface: Typeface, private val book: ExerciseArtBook
) {
    private val panelWidth = layout.panelWidth
    private val panelHeight = layout.panelHeight
    /** Smaller drawings and letters on a panel that is lower than the preview's. */
    private val part = min(1f, panelHeight / 700f)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = this@OpeningPanelPainter.typeface; textAlign = Paint.Align.CENTER }

    /** [resolution] = pixels per unit. */
    fun picture(panel: OpeningPanel, resolution: Float): Bitmap {
        val bitmap = Bitmap.createBitmap((panelWidth * resolution).toInt().coerceAtLeast(1), (panelHeight * resolution).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { scale(resolution, resolution); draw(panel) }
        bitmap.prepareToDraw()
        return bitmap
    }

    private fun Canvas.draw(panel: OpeningPanel) {
        val content = panel.content
        val isRed = content is PanelContent.Record
        val random = SeededRandom(panel.seed)
        fun inset() = 4 + random.next() * 22
        val frame = Path().apply {
            moveTo(inset(), inset())
            lineTo(panelWidth - inset(), inset())
            lineTo(panelWidth - inset(), panelHeight - inset())
            lineTo(inset(), panelHeight - inset())
            close()
        }
        drawPath(frame, fill.colored(if (isRed) colors.red else colors.panel))
        save()
        clipPath(frame)
        drawSpeedLines(random, isRed, hasWords = content !is PanelContent.Lift && !isRed)
        when (content) {
            is PanelContent.Lift -> drawLift(content)
            is PanelContent.Words -> drawWords(content.text, colors.ink)
            is PanelContent.SoundWord -> drawWords(content.text, colors.red)
            is PanelContent.BestSet -> drawWords("${WeightFormatter.format(content.weightKg)}\n× ${content.reps}", colors.ink)
            is PanelContent.Record -> drawRecord(content)
        }
        restore()
        line.strokeJoin = Paint.Join.MITER
        drawPath(frame, line.colored(colors.ink, 11f))
        line.strokeJoin = Paint.Join.ROUND
    }

    private fun Canvas.drawSpeedLines(random: SeededRandom, isRed: Boolean, hasWords: Boolean) {
        val short = min(panelWidth, panelHeight)
        val x = panelWidth * (0.35f + random.next() * 0.3f)
        val y = panelHeight * (0.4f + random.next() * 0.2f)
        val far = 1_200f * maxOf(panelWidth, panelHeight) / 700f
        val lines = Path()
        repeat(SPEED_LINES) { index ->
            val angle = index.toFloat() / SPEED_LINES * 6.283f + random.next() * 0.09f
            val half = 0.006f + random.next() * 0.02f
            val start = short * (if (hasWords) 0.5f else 0.46f) + random.next() * 110
            lines.moveTo(x + cos(angle) * start, y + sin(angle) * start)
            lines.lineTo(x + cos(angle - half) * far, y + sin(angle - half) * far)
            lines.lineTo(x + cos(angle + half) * far, y + sin(angle + half) * far)
            lines.close()
        }
        drawPath(lines, fill.colored(if (isRed) FullColour.Line else colors.ink, alpha = if (isRed) 0.9f else 0.8f))
    }

    private fun Canvas.drawLift(lift: PanelContent.Lift) {
        val normal = LiftColors(body = colors.ink, machine = colors.machine, line = colors.panel, muscle = colors.redText)
        val zoom = when (lift.crop) {
            OpeningCrop.WHOLE -> if (lift.isFirst) 1.12f else 1f
            OpeningCrop.MIDDLE -> 1.75f
            OpeningCrop.LEGS, OpeningCrop.LEFT, OpeningCrop.RIGHT -> 2.1f
        }
        val scale = LIFT_SCALE * part * zoom
        val floor = panelHeight * FLOOR
        val bounds = boundsOf(lift.art, lift.side)
        // The point of the drawing that comes to the middle of the panel.
        fun show(x: Float, y: Float) = drawFigure(lift.art, lift.side, panelWidth / 2 - x * scale, panelHeight / 2 - y * scale, scale, normal)
        when (lift.crop) {
            OpeningCrop.WHOLE -> drawFigure(lift.art, lift.side, panelWidth / 2, floor, scale, normal)
            OpeningCrop.MIDDLE -> drawFigure(lift.art, lift.side, panelWidth / 2, floor + 170 * part, scale, normal)
            OpeningCrop.LEGS -> show(bounds.centerX(), bounds.bottom - bounds.height() * 0.25f)
            OpeningCrop.LEFT -> show(bounds.left + bounds.width() * 0.25f, bounds.top + bounds.height() * 0.35f)
            OpeningCrop.RIGHT -> show(bounds.right - bounds.width() * 0.25f, bounds.top + bounds.height() * 0.35f)
        }
    }

    private fun Canvas.drawRecord(record: PanelContent.Record) {
        val onRed = LiftColors(body = FullColour.Line, machine = MangaDay.muted, line = FullColour.White, muscle = null)
        drawFigure(record.art, DrawingSide.FINISH, panelWidth / 2, panelHeight * FLOOR - 60 * part, LIFT_SCALE * part * 0.86f, onRed)
        save()
        translate(panelWidth / 2, 0f)
        rotate(degrees(-0.05f))
        drawOutlined("PR", -110f / 560f * panelWidth, 190 * part, 170 * part, FullColour.Line, FullColour.White, 24 * part)
        val set = "${WeightFormatter.format(record.weightKg)} × ${record.reps}"
        drawOutlined(set, -24 * part, panelHeight - 52 * part, fitted(listOf(set), 66 * part, panelWidth * 0.84f), FullColour.Line, FullColour.White, 20 * part)
        restore()
    }

    private fun Canvas.drawWords(words: String, color: Color) {
        val lines = words.split('\n')
        val size = fitted(lines, 150f, panelWidth * 0.84f)
        save()
        translate(panelWidth / 2, panelHeight / 2)
        rotate(degrees(-0.09f))
        lines.forEachIndexed { index, word -> drawOutlined(word, 0f, (index - (lines.size - 1) / 2f) * size * 1.12f + size * 0.36f, size, color, colors.panel, 26f) }
        restore()
    }

    private fun Canvas.drawOutlined(words: String, x: Float, y: Float, size: Float, color: Color, outline: Color, outlineWidth: Float) {
        text.textSize = size
        text.style = Paint.Style.STROKE
        text.strokeJoin = Paint.Join.ROUND
        drawText(words, x, y, text.colored(outline, outlineWidth))
        text.style = Paint.Style.FILL
        drawText(words, x, y, text.colored(color))
    }

    private fun fitted(lines: List<String>, size: Float, maxWidth: Float): Float {
        text.textSize = size
        return size * min(1f, maxWidth / lines.maxOf(text::measureText))
    }

    /** [muscle] null = not drawn: on red it can't be seen. */
    private class LiftColors(val body: Color, val machine: Color, val line: Color, val muscle: Color?)

    /** An exercise stands with the middle of its floor at [x], [floor]. */
    private fun Canvas.drawFigure(art: LiftArt, side: DrawingSide, x: Float, floor: Float, scale: Float, with: LiftColors) {
        save()
        translate(x, floor)
        scale(scale, scale)
        val layers = layersOf(art, side)
        if (layers == null) drawPose(art, with) else layers.forEach { layer ->
            val color = when (layer.tone) {
                DrawingTone.BODY -> with.body
                DrawingTone.MACHINE -> with.machine
                DrawingTone.MUSCLE -> with.muscle ?: return@forEach
            }
            val path = layer.path.asAndroidPath()
            // The muscle lies on the body, without a line around it.
            if (layer.tone != DrawingTone.MUSCLE) drawPath(path, line.colored(with.line, 6f))
            drawPath(path, fill.colored(color))
            layer.rings.forEach { drawCircle(it.center.x, it.center.y, it.radius, line.colored(with.line, 2.4f)) }
            layer.dots.forEach { drawCircle(it.center.x, it.center.y, it.radius, fill.colored(with.line)) }
        }
        restore()
    }

    /** An exercise without its own drawing. */
    private fun Canvas.drawPose(art: LiftArt, with: LiftColors) {
        val strokes = strokesOf(art.pose)
        translate(-ART_WIDTH / 2, -ART_HEIGHT)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(this), Size(ART_WIDTH, ART_HEIGHT)) {
            drawHero(strokes, shapePaths(strokes), fill = with.body, outline = with.line)
        }
    }

    private fun layersOf(art: LiftArt, side: DrawingSide): List<DrawnLayer>? = art.exerciseId?.let { book.layersOf(it, side) }?.takeIf { it.isNotEmpty() }

    /** The lifter and the weights, without the machine. */
    private fun boundsOf(art: LiftArt, side: DrawingSide): RectF {
        val layers = layersOf(art, side) ?: return RectF(-ART_WIDTH / 2, -ART_HEIGHT, ART_WIDTH / 2, 0f)
        val all = RectF()
        val one = RectF()
        layers.filter { it.tone == DrawingTone.BODY }.ifEmpty { layers }.forEach {
            @Suppress("DEPRECATION") it.path.asAndroidPath().computeBounds(one, true)
            all.union(one)
        }
        return all
    }

    private companion object {
        const val SPEED_LINES = 54
        const val LIFT_SCALE = 2.05f
        /** The floor of a drawing, from the top of the panel. */
        const val FLOOR = 0.86f
    }
}

internal fun degrees(radians: Float): Float = Math.toDegrees(radians.toDouble()).toFloat()

/** The same paint in another colour: they're used again and again, 60 times a second. */
internal fun Paint.colored(color: Color, lineWidth: Float = strokeWidth, alpha: Float = 1f): Paint = apply {
    this.color = color.toArgb()
    this.alpha = (alpha * 255).toInt()
    strokeWidth = lineWidth
}
