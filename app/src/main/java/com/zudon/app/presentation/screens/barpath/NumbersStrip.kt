package com.zudon.app.presentation.screens.barpath

import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.tooling.preview.Preview
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MeasurementConfidence
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.VideoColors

// All sizes are in 1/390 of the picture's width, like in OverlayPainter, before [stripScale].
private const val TOP_EDGE = 3f
private const val LABEL_HEIGHT = 19f
private const val LABEL_GAP = 2f
private const val ROW_HEIGHT = 13.5f
private const val STRIP_PAD_Y = 1.5f
private const val STRIP_PAD_X = 6f
private const val COLUMN_GAP = 8f
private const val STRIP_TEXT = 12f
private const val SMALLEST_LABEL_TEXT = 9.5f

/** From the top of the picture to the bottom of the strip, with the label above it. */
private const val BLOCK_HEIGHT = TOP_EDGE + LABEL_HEIGHT + LABEL_GAP + 2 * ROW_HEIGHT + 2 * STRIP_PAD_Y

/** The label and the strip take at most this share of the picture's height. */
private const val MAX_HEIGHT_SHARE = 0.25f

/** The strip's text may get this much smaller to fit; below that a value is left out. */
private const val READABLE_SCALE = 0.9f

/** The path's line and the dot are wider than the point they are drawn on. */
private const val PATH_MARGIN = 5f

private const val PEAK = "Peak"
private const val DOWN = "Down"

/** The names of the numbers box that are shorter in the strip. */
private val STRIP_NAMES = mapOf("Peak (approx.)" to PEAK, "Average power" to "Power", "Lowering" to DOWN)

/** The widest value there can be under each name, so nothing moves while the numbers run. */
private val WIDEST_VALUES = mapOf(
    "Speed" to "-0.00 m/s", "Height" to "000 cm", "Average" to "0.00 m/s", PEAK to "0.00 m/s", "Power" to "0.00 hp", "ROM" to "000 cm", DOWN to "0.00 s"
)

/** A picture that is wider than high has its numbers in a low strip; every other one has the numbers box. */
internal fun hasNumbersStrip(videoWidthPx: Int, videoHeightPx: Int) = videoWidthPx > videoHeightPx

/** How much smaller the label and the strip have to be to stay within a quarter of the picture's height; 1 = as they are. */
internal fun stripScale(videoWidthPx: Int, videoHeightPx: Int): Float =
    minOf(1f, MAX_HEIGHT_SHARE * videoHeightPx / videoWidthPx * OverlayPainter.DESIGN_WIDTH / BLOCK_HEIGHT)

/** Where the strip ends when it's at the top, as a share of the picture's height. */
internal fun stripEndShare(videoWidthPx: Int, videoHeightPx: Int): Float =
    BLOCK_HEIGHT * stripScale(videoWidthPx, videoHeightPx) / OverlayPainter.DESIGN_WIDTH * videoWidthPx / videoHeightPx

/** True = at the top the bar path would go behind the strip, now or later in the video. Always counts the label, so it's one answer per video. */
internal fun stripAtBottom(samples: List<BarPathSample>, reps: List<RepMetrics>, videoWidthPx: Int, videoHeightPx: Int): Boolean {
    if (!hasNumbersStrip(videoWidthPx, videoHeightPx)) return false
    val pathTop = pathTopPx(samples, reps) ?: return false
    return pathTop - PATH_MARGIN * videoWidthPx / OverlayPainter.DESIGN_WIDTH < stripEndShare(videoWidthPx, videoHeightPx) * videoHeightPx
}

/**
 * The highest place (px from the top) the drawn path gets to on any frame. The path so far is put on every frame, as
 * in [overlaySegments], because it moves in the picture when the phone moves. Null = no path.
 */
internal fun pathTopPx(samples: List<BarPathSample>, reps: List<RepMetrics>): Double? {
    var rawTop: Double? = null
    var top: Double? = null
    var left = 0.0; var right = 0.0; var high = 0.0; var low = 0.0
    var hasStable = false
    samples.sortedBy { it.timestampMs }.forEach { sample ->
        if (!sample.interpolated && phaseAt(sample.timestampMs, reps) != null) {
            rawTop = minOf(rawTop ?: sample.pictureYPx, sample.pictureYPx)
            top = minOf(top ?: sample.pictureYPx, sample.pictureYPx)
            if (sample.stableXPx != null && sample.stableYPx != null) {
                val x = sample.referenceXPx
                val y = sample.referenceYPx
                left = if (hasStable) minOf(left, x) else x
                right = if (hasStable) maxOf(right, x) else x
                high = if (hasStable) minOf(high, y) else y
                low = if (hasStable) maxOf(low, y) else y
                hasStable = true
            }
        }
        val soFar = top ?: return@forEach
        val onto = if (hasStable) ontoFrame(sample) else null
        top = if (onto == null) minOf(soFar, rawTop ?: soFar)
        else listOf(left to high, right to high, left to low, right to low).fold(soFar) { best, (x, y) -> minOf(best, onto(x, y).second) }
    }
    return top
}

/** The values the strip shows, and how much smaller its text is than normal. */
internal class StripFit(val names: List<String>, val textScale: Float)

/**
 * Leaves out Peak, then Down too, until the rest fits in [available] with readable text. [widths] = every name with the
 * width of its column, [estWidth] = of "est." at the end (0 = none).
 */
internal fun fitStrip(widths: Map<String, Float>, estWidth: Float, available: Float): StripFit {
    fun fit(leftOut: Set<String>): StripFit {
        val columns = widths.filterKeys { it !in leftOut }
        val gaps = columns.size - 1 + if (estWidth > 0f) 1 else 0
        val needed = columns.values.sum() + estWidth + gaps * COLUMN_GAP + 2 * STRIP_PAD_X
        return StripFit(columns.keys.toList(), minOf(1f, available / needed))
    }
    val choices = listOf(emptySet(), setOf(PEAK), setOf(PEAK, DOWN)).map(::fit)
    return choices.firstOrNull { it.textScale >= READABLE_SCALE } ?: choices.last()
}

/** The numbers box's lines ([numberLines]) with the short names of the strip. */
internal fun stripLines(lines: List<Pair<String, String>>) = lines.map { (name, value) -> (STRIP_NAMES[name] ?: name) to value }

/**
 * The label, PR and the strip with the numbers, for a video that is wider than high. Only depends on the picture's
 * size, never on the text size of the phone, so the screen and the saved video are the same.
 */
internal class StripPainter(private val scene: OverlayScene, fonts: OverlayFonts) {

    private val scale = stripScale(scene.videoWidthPx, scene.videoHeightPx)
    /** The picture's width in the units of this file. */
    private val pictureWidth = OverlayPainter.DESIGN_WIDTH / scale
    private val hasLowering = scene.reps.any { it.eccentricEndMs != null }
    private val estimated = scene.level == ConfidenceLevel.AMBER
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.text; fontFeatureSettings = "tnum" }
    private val prText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.display; color = VideoColors.Dark.toArgb() }

    private val prWidth = scene.prLabel?.let { widthOf(prText, it, PR_TEXT) + 2 * LABEL_PAD_X } ?: 0f
    private val labelSpace = pictureWidth - 2 * OVERLAY_INSET_DP - 2 * LABEL_PAD_X - if (prWidth > 0f) prWidth + PR_GAP else 0f
    private val labelSize = scene.label?.let { (STRIP_TEXT * labelSpace / widthOf(text, it, STRIP_TEXT)).coerceIn(SMALLEST_LABEL_TEXT, STRIP_TEXT) } ?: STRIP_TEXT
    /** On one line. Too long: cut in the middle, so the lift and the weight stay. */
    private val label = scene.label?.let {
        text.textSize = labelSize * MEASURE
        TextUtils.ellipsize(it, text, labelSpace * MEASURE, TextUtils.TruncateAt.MIDDLE).toString()
    }

    private val widths = linesAt(0L).associate { (name, _) ->
        name to maxOf(widthOf(text, name, STRIP_TEXT), WIDEST_VALUES[name]?.let { widthOf(text, it, STRIP_TEXT) } ?: 0f)
    }
    private val estWidth = if (estimated) widthOf(text, EST, STRIP_TEXT) else 0f
    private val fit = fitStrip(widths, estWidth, pictureWidth)

    private fun linesAt(timeMs: Long) = stripLines(numberLines(readoutAt(timeMs, scene.reps), scene.level, scene.meanPowerWatts, hasLowering))

    /** Measured large, so rounding to whole pixels doesn't matter. */
    private fun widthOf(paint: TextPaint, words: String, size: Float): Float {
        paint.textSize = size * MEASURE
        return paint.measureText(words) / MEASURE
    }

    /** The strip goes over the full width, so it only moves up and down. */
    fun numbersLayout(picture: FittedRect): NumbersLayout {
        val unit = picture.width / pictureWidth
        val rows = if (scene.level == ConfidenceLevel.RED) 1 else 2
        val top = if (label != null || scene.prLabel != null) (TOP_EDGE + LABEL_HEIGHT + LABEL_GAP) * unit else 0f
        return NumbersLayout(
            FittedRect(picture.left, picture.top + top, picture.width, picture.height - top),
            picture.width, (rows * ROW_HEIGHT + 2 * STRIP_PAD_Y) * unit, unit, isStrip = true
        )
    }

    fun draw(canvas: Canvas, picture: FittedRect, timeMs: Long, numbersPlace: NumbersPlace) {
        val unit = picture.width / pictureWidth
        drawLabel(canvas, picture, unit)
        if (scene.showNumbers) drawStrip(canvas, picture, timeMs, unit, numbersLayout(picture).boxAt(numbersPlace))
    }

    private fun drawLabel(canvas: Canvas, picture: FittedRect, unit: Float) {
        val top = picture.top + TOP_EDGE * unit
        val height = LABEL_HEIGHT * unit
        val corner = 5f * unit
        var x = picture.left + OVERLAY_INSET_DP * unit
        if (label != null) {
            text.textSize = labelSize * unit
            val width = text.measureText(label) + 2 * LABEL_PAD_X * unit
            fill.color = OverlayPainter.LABEL_ARGB
            canvas.drawRoundRect(x, top, x + width, top + height, corner, corner, fill)
            text.color = VideoColors.Light.toArgb()
            canvas.drawText(label, x + LABEL_PAD_X * unit, baseline(text, top, height), text)
            x += width + PR_GAP * unit
        }
        if (scene.prLabel != null) {
            prText.textSize = PR_TEXT * unit
            fill.color = VideoColors.Gold.toArgb()
            canvas.drawRoundRect(x, top, x + prWidth * unit, top + height, corner, corner, fill)
            canvas.drawText(scene.prLabel, x + LABEL_PAD_X * unit, baseline(prText, top, height), prText)
        }
    }

    private fun drawStrip(canvas: Canvas, picture: FittedRect, timeMs: Long, unit: Float, box: FittedRect) {
        val lines = linesAt(timeMs).filter { it.first in fit.names }
        val rowHeight = ROW_HEIGHT * unit
        val rows = if (scene.level == ConfidenceLevel.RED) 1 else 2
        fill.color = OverlayPainter.BOX_ARGB
        canvas.drawRect(box.left, box.top, box.left + box.width, box.top + box.height, fill)

        val textUnit = unit * fit.textScale
        text.textSize = STRIP_TEXT * textUnit
        val nameTop = box.top + STRIP_PAD_Y * unit
        val valueTop = nameTop + rowHeight
        // What is left over goes between the columns, so they fill the whole width.
        val gaps = lines.size - 1 + if (estimated) 1 else 0
        val columnsWidth = (lines.sumOf { widths.getValue(it.first).toDouble() }.toFloat() + estWidth) * textUnit
        val gap = if (gaps > 0) (picture.width - 2 * STRIP_PAD_X * textUnit - columnsWidth) / gaps else 0f
        var x = picture.left + STRIP_PAD_X * textUnit
        text.color = VideoColors.Light.toArgb()
        lines.forEach { (name, value) ->
            canvas.drawText(name, x, baseline(text, nameTop, rowHeight), text)
            if (rows == 2) canvas.drawText(value, x, baseline(text, valueTop, rowHeight), text)
            x += widths.getValue(name) * textUnit + gap
        }
        if (estimated) {
            text.color = VideoColors.Orange.toArgb()
            canvas.drawText(EST, x, baseline(text, valueTop, rowHeight), text)
        }
    }

    private companion object {
        const val MEASURE = 20f
        const val EST = "est."
        const val LABEL_PAD_X = 7f
        const val PR_TEXT = 14f
        const val PR_GAP = 5f
    }
}

/** [topShare] = how high the bar gets, as a share of the picture's height. */
@Composable
private fun OverlayPreview(videoWidthPx: Int, videoHeightPx: Int, topShare: Double = 0.5) = ZudonTheme {
    val rep = previewRep(1, 0, 0.41)
    val samples = (0..40).map { i ->
        BarPathSample(timestampMs = i * 40L, xPx = videoWidthPx * 0.6, yPx = videoHeightPx * (0.8 - (0.8 - topShare) * i / 40))
    }
    val state = BarPathCaptureUiState(
        repResults = listOf(rep), trackedSamples = samples, videoWidthPx = videoWidthPx, videoHeightPx = videoHeightPx, hasWeight = true,
        resultLabel = "Deadlift (Barbell) · Set 2/4 · Work · 200 kg × 1", confidence = MeasurementConfidence(ConfidenceLevel.AMBER, 2.0, 0.0, 120)
    )
    val painter = rememberOverlayPainter(state, listOfNotNull(rep.analysis.metrics), showNumbers = true, showLabel = true)
    Canvas(Modifier.fillMaxWidth().aspectRatio(videoWidthPx.toFloat() / videoHeightPx).background(VideoColors.Muted)) {
        painter.draw(drawContext.canvas.nativeCanvas, FittedRect(0f, 0f, size.width, size.height), timeMs = 1500L)
    }
}

@Preview(name = "Wider than high", widthDp = 390)
@Composable
private fun WideOverlayPreview() = OverlayPreview(1920, 1080)

@Preview(name = "Wider than high, bar goes high", widthDp = 390)
@Composable
private fun WideHighOverlayPreview() = OverlayPreview(1920, 1080, topShare = 0.1)

@Preview(name = "Square", widthDp = 390)
@Composable
private fun SquareOverlayPreview() = OverlayPreview(1080, 1080)

@Preview(name = "Higher than wide", widthDp = 390)
@Composable
private fun HighOverlayPreview() = OverlayPreview(1080, 1920)
