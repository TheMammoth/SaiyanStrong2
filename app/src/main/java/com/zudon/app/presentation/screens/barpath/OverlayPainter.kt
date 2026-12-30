package com.zudon.app.presentation.screens.barpath

import com.zudon.app.presentation.theme.LocalVideoAccent
import com.zudon.app.presentation.theme.VideoColors
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.zudon.app.R
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.util.PowerFormatter
import kotlin.math.ceil

/** Everything drawn over an analysed video, apart from the time. */
internal data class OverlayScene(
    val samples: List<BarPathSample>,
    val reps: List<RepMetrics>,
    /** The frame size [samples] are in. */
    val videoWidthPx: Int,
    val videoHeightPx: Int,
    /** RED = the path in one colour and no numbers; AMBER marks the numbers "est.". */
    val level: ConfidenceLevel,
    /** Lift coloured by bar speed, lowering light blue. */
    val colorBySpeed: Boolean,
    val showNumbers: Boolean,
    /** Of the numbers box or the strip: moved by the user, else [OverlayPainter.automaticPlace]. */
    val numbersPlace: NumbersPlace,
    val label: String?,
    /** "1RM PR" or "Rep PR"; null = no PR. */
    val prLabel: String?,
    val liftArgb: Int,
    val loweringArgb: Int,
    /** Average power (W) of each rep, by its lift-off (ms). Empty without a weight. */
    val meanPowerWatts: Map<Long, Double> = emptyMap(),
)

internal class OverlayFonts(val text: Typeface?, val display: Typeface?)

/**
 * Draws the bar path, the dot, the label, PR and the numbers box for one moment of the video. The result
 * player, the "Save video" preview and the exported video all draw with this, so they can't differ. Every size
 * is a share of the picture's width. Keeps its paints: use one painter per thread (see [copy]).
 */
internal class OverlayPainter(val scene: OverlayScene, private val fonts: OverlayFonts) {

    private val samples = scene.samples.sortedBy { it.timestampMs }
    private val segmentInfo = segmentInfo(samples, scene.reps)
    private val hasLowering = scene.reps.any { it.eccentricEndMs != null }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.text; fontFeatureSettings = "tnum" }
    private val prText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.display; color = VideoColors.Dark.toArgb() }
    private val strip = if (hasNumbersStrip(scene.videoWidthPx, scene.videoHeightPx)) StripPainter(scene, fonts) else null
    /** The names in the numbers box are the same during the whole video. */
    private val numberNames = numberLines(readoutAt(0L, scene.reps), scene.level, scene.meanPowerWatts, hasLowering).map { it.first }
    private var labelLayout: StaticLayout? = null
    private var labelKey: Pair<Int, Float>? = null

    fun copy() = OverlayPainter(scene, fonts)

    /**
     * [picture] = where the video is on [canvas] (px), [timeMs] = original-video time. [minTextPx] and
     * [closeCornerPx] are for the result screen only: readable text on a small picture, and room for the close
     * button in the corner. A video that is wider than high doesn't use them: it looks the same everywhere.
     * [numbersPlace] and [isDragged] are for the numbers under the user's finger; they get a thin light edge.
     */
    fun draw(
        canvas: Canvas, picture: FittedRect, timeMs: Long, minTextPx: Float = 0f, closeCornerPx: Float = 0f,
        numbersPlace: NumbersPlace = scene.numbersPlace, isDragged: Boolean = false,
    ) {
        val unit = picture.width / DESIGN_WIDTH
        if (unit <= 0f) return
        canvas.save()
        canvas.clipRect(picture.left, picture.top, picture.left + picture.width, picture.top + picture.height)
        drawPath(canvas, picture, timeMs, unit)
        if (strip != null) strip.draw(canvas, picture, timeMs, numbersPlace)
        else drawTop(canvas, picture, timeMs, maxOf(unit, minTextPx / TEXT_SIZE), closeCornerPx, numbersPlace)
        if (isDragged) numbersLayout(picture, minTextPx, closeCornerPx)?.let { drawEdge(canvas, it, numbersPlace) }
        canvas.restore()
    }

    /** Where the numbers can be in [picture] and how big they are, with the same values as in [draw]; null = they aren't shown. */
    fun numbersLayout(picture: FittedRect, minTextPx: Float = 0f, closeCornerPx: Float = 0f): NumbersLayout? {
        if (!scene.showNumbers || picture.width <= 0f) return null
        if (strip != null) return strip.numbersLayout(picture)
        val unit = maxOf(picture.width / DESIGN_WIDTH, minTextPx / TEXT_SIZE)
        val place = pictureOverlayPlace(picture, OVERLAY_INSET_DP * unit, closeCornerPx)
        return boxLayout(picture, place, labelRowHeight(place, unit), unit)
    }

    /** Where the numbers start: one place for the whole video, away from the bar and its plate ([plateRadiusPx], video px; null = no plate). */
    fun automaticPlace(plateRadiusPx: Double?): NumbersPlace {
        val width = scene.videoWidthPx
        val height = scene.videoHeightPx
        if (strip != null) return if (stripAtBottom(samples, scene.reps, width, height)) NumbersPlace.BOTTOM_LEFT else NumbersPlace.TOP_LEFT
        val picture = FittedRect(0f, 0f, width.toFloat(), height.toFloat())
        val layout = numbersLayout(picture, minTextPx = TEXT_SIZE * SCREEN_TEXT * width / DESIGN_WIDTH) ?: return NumbersPlace.TOP_LEFT
        return automaticCorner(layout, videoSpots(samples, scene.reps, width, height, plateRadiusPx), readoutOnLeft(samples, scene.reps, width))
    }

    private fun drawPath(canvas: Canvas, picture: FittedRect, timeMs: Long, unit: Float) {
        val sx = picture.width / scene.videoWidthPx
        val sy = picture.height / scene.videoHeightPx
        fun x(v: Double) = picture.left + v.toFloat() * sx
        fun y(v: Double) = picture.top + v.toFloat() * sy
        val segments = overlaySegments(samples, scene.reps, timeMs, scene.videoWidthPx, scene.videoHeightPx, segmentInfo)
        val bySpeed = scene.colorBySpeed && scene.level != ConfidenceLevel.RED
        fun width(seg: PathSegment) = unit * when {
            seg.phase == PathPhase.CONCENTRIC -> 3f
            else -> LOWERING_WIDTH
        }
        // A thin dark edge first, so the path is readable on light clothes.
        line.color = EDGE_ARGB
        segments.forEach { seg ->
            line.strokeWidth = width(seg) + 2f * unit
            canvas.drawLine(x(seg.x0), y(seg.y0), x(seg.x1), y(seg.y1), line)
        }
        // The lift goes on top of the lowering.
        val (lifts, lowerings) = segments.partition { it.phase == PathPhase.CONCENTRIC }
        (lowerings + lifts).forEach { seg ->
            val lift = seg.phase == PathPhase.CONCENTRIC
            line.color = when {
                !bySpeed -> if (lift) scene.liftArgb else scene.loweringArgb
                lift -> speedColorArgb(seg.speedMs, seg.repPeakMs)
                else -> VideoColors.Lowering.toArgb()
            }
            line.strokeWidth = width(seg)
            canvas.drawLine(x(seg.x0), y(seg.y0), x(seg.x1), y(seg.y1), line)
        }
        barPosition(samples, timeMs, scene.videoWidthPx, scene.videoHeightPx)?.let { (barX, barY) ->
            fill.color = VideoColors.Light.toArgb()
            canvas.drawCircle(x(barX), y(barY), 5f * unit, fill)
            fill.color = scene.liftArgb
            canvas.drawCircle(x(barX), y(barY), 3.5f * unit, fill)
        }
    }

    /** The label with PR, and the numbers box under it. */
    private fun drawTop(canvas: Canvas, picture: FittedRect, timeMs: Long, unit: Float, closeCornerPx: Float, numbersPlace: NumbersPlace) {
        val place = pictureOverlayPlace(picture, OVERLAY_INSET_DP * unit, closeCornerPx)
        val rowHeight = labelRowHeight(place, unit)
        if (rowHeight > 0f) drawLabelRow(canvas, place, unit, rowHeight)
        if (scene.showNumbers) drawNumbers(canvas, boxLayout(picture, place, rowHeight, unit), numbersPlace, timeMs)
    }

    private fun labelRowHeight(place: OverlayPlace, unit: Float): Float {
        text.textSize = TEXT_SIZE * unit
        return maxOf(drawLabelRow(null, place, unit), place.labelMinHeight)
    }

    /** Returns the height the row needs; draws it centred in [rowHeight] on [canvas], null = only the height. */
    private fun drawLabelRow(canvas: Canvas?, place: OverlayPlace, unit: Float, rowHeight: Float = 0f): Float {
        val left = place.left + place.labelIndent
        prText.textSize = 18f * unit
        val prWidth = scene.prLabel?.let { prText.measureText(it) + 20f * unit } ?: 0f
        val prHeight = if (scene.prLabel != null) 26f * unit else 0f
        val padX = 8f * unit
        val padY = 4f * unit
        val gap = if (scene.prLabel != null) 6f * unit else 0f
        val layout = scene.label?.let { labelLayout(it, (place.width - place.labelIndent - prWidth - gap - 2 * padX).toInt()) }
        val labelHeight = layout?.let { it.height + 2 * padY } ?: 0f
        if (canvas == null) return maxOf(labelHeight, prHeight)
        var x = left
        if (layout != null) {
            val top = place.top + (rowHeight - labelHeight) / 2f
            val width = (0 until layout.lineCount).maxOf { layout.getLineWidth(it) } + 2 * padX
            fill.color = LABEL_ARGB
            canvas.drawRoundRect(x, top, x + width, top + labelHeight, 6f * unit, 6f * unit, fill)
            text.color = VideoColors.Light.toArgb()
            canvas.save()
            canvas.translate(x + padX, top + padY)
            layout.draw(canvas)
            canvas.restore()
            x += width + gap
        }
        if (scene.prLabel != null) {
            val top = place.top + (rowHeight - prHeight) / 2f
            fill.color = VideoColors.Gold.toArgb()
            canvas.drawRoundRect(x, top, x + prWidth, top + prHeight, 8f * unit, 8f * unit, fill)
            canvas.drawText(scene.prLabel, x + 10f * unit, baseline(prText, top, prHeight), prText)
        }
        return rowHeight
    }

    /** Up to two lines, so the weight at the end isn't cut off. Laid out again only when the size changes. */
    private fun labelLayout(label: String, width: Int): StaticLayout? {
        if (width <= 0) return null
        val key = width to text.textSize
        labelLayout?.takeIf { key == labelKey }?.let { return it }
        return StaticLayout.Builder.obtain(label, 0, label.length, text, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
            .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build()
            .also { labelLayout = it; labelKey = key }
    }

    /** The room under the label and the size of the box. [wantedUnit] gets smaller when the whole box would cover too much of the picture. */
    private fun boxLayout(picture: FittedRect, place: OverlayPlace, labelRowHeight: Float, wantedUnit: Float): NumbersLayout {
        val inset = OVERLAY_INSET_DP * wantedUnit
        val top = place.top + if (labelRowHeight > 0f) labelRowHeight + inset else 0f
        val maxHeight = picture.top + picture.height - inset - top
        val rows = numberNames.size + if (scene.level == ConfidenceLevel.AMBER) 1 else 0
        // From the names and the widest value there can be, not from the values shown now: the box never changes its size.
        fun widthAt(unit: Float): Float {
            text.textSize = TEXT_SIZE * unit
            val values = if (scene.level == ConfidenceLevel.RED) 0f else ceil(text.measureText(WIDEST_VALUE)) + 10f * unit
            return ceil(numberNames.maxOf { text.measureText(it) }) + values + 20f * unit
        }
        val unit = wantedUnit * numbersBoxScale(widthAt(wantedUnit), (rows * 18f + 12f) * wantedUnit, place.width, maxHeight)
        return NumbersLayout(FittedRect(place.left, top, place.width, maxHeight), widthAt(unit), (rows * 18f + 12f) * unit, unit, isStrip = false)
    }

    private fun drawNumbers(canvas: Canvas, layout: NumbersLayout, numbersPlace: NumbersPlace, timeMs: Long) {
        val lines = numberLines(readoutAt(timeMs, scene.reps), scene.level, scene.meanPowerWatts, hasLowering)
        val (left, top, width, height) = layout.boxAt(numbersPlace)
        val unit = layout.unit
        text.textSize = TEXT_SIZE * unit
        val padX = 10f * unit
        val padY = 6f * unit
        val lineHeight = 18f * unit
        fill.color = BOX_ARGB
        canvas.drawRoundRect(left, top, left + width, top + height, 6f * unit, 6f * unit, fill)
        text.color = VideoColors.Light.toArgb()
        var y = top + padY
        lines.forEach { (name, value) ->
            canvas.drawText(name, left + padX, baseline(text, y, lineHeight), text)
            canvas.drawText(value, left + width - padX - text.measureText(value), baseline(text, y, lineHeight), text)
            y += lineHeight
        }
        if (scene.level == ConfidenceLevel.AMBER) {
            text.color = VideoColors.Orange.toArgb()
            canvas.drawText("est.", left + padX, baseline(text, y, lineHeight), text)
        }
    }

    /** Inside the box, so it's also whole at the edge of the picture. */
    private fun drawEdge(canvas: Canvas, layout: NumbersLayout, numbersPlace: NumbersPlace) {
        val (left, top, width, height) = layout.boxAt(numbersPlace)
        val corner = if (layout.isStrip) 0f else 6f * layout.unit
        line.color = VideoColors.Light.toArgb()
        line.strokeWidth = 1.5f * layout.unit
        val half = line.strokeWidth / 2
        canvas.drawRoundRect(left + half, top + half, left + width - half, top + height - half, corner, corner, line)
    }

    companion object {
        /** Sizes below are in 1/390 of the picture's width: about 1 dp when the picture fills a phone. */
        const val DESIGN_WIDTH = 390f
        private const val TEXT_SIZE = 13f
        /** Text can be bigger on the result screen than in the saved video ([draw], minTextPx): the automatic place is right for both. */
        private const val SCREEN_TEXT = 1.2f
        private const val LOWERING_WIDTH = 2.5f
        /** The digits are all equally wide; a bar on its way down has a minus. */
        private const val WIDEST_VALUE = "-0.00 m/s"
        private val EDGE_ARGB = VideoColors.Dark.copy(alpha = 0.7f).toArgb()
        val LABEL_ARGB = VideoColors.Dark.copy(alpha = 0.6f).toArgb()
        val BOX_ARGB = VideoColors.Dark.copy(alpha = 0.75f).toArgb()
    }
}

/** Where to draw text so that it's in the middle of a row of [height]. */
internal fun baseline(paint: Paint, top: Float, height: Float) = top + (height - paint.descent() - paint.ascent()) / 2f

/** The numbers box takes at most this share of the picture's width, whatever the text size of the phone. */
private const val NUMBERS_MAX_WIDTH = 0.6f

/** How much smaller the numbers box has to be to leave the lift free and to fit above the bottom of the picture; 1 = as it is. */
internal fun numbersBoxScale(width: Float, height: Float, pictureWidth: Float, maxHeight: Float): Float {
    if (width <= 0f || height <= 0f || pictureWidth <= 0f || maxHeight <= 0f) return 1f
    return minOf(1f, NUMBERS_MAX_WIDTH * pictureWidth / width, maxHeight / height)
}

/**
 * The lines of the numbers box: name and value, "—" while it isn't known yet. The names are the same during the whole
 * video. [meanPowerWatts] = the final one of each rep, by its lift-off (ms); empty = no weight, so no power line.
 * [hasLowering] = a rep in this video has one.
 */
internal fun numberLines(
    readout: LiveReadout, level: ConfidenceLevel, meanPowerWatts: Map<Long, Double> = emptyMap(), hasLowering: Boolean = false,
): List<Pair<String, String>> {
    if (level == ConfidenceLevel.RED) return listOf("Path only" to "")
    val lift = readout.lift
    val powerWatts = readout.rep?.let { meanPowerWatts[it.liftOffMs] }
    return buildList {
        add("Speed" to (readout.speedMs?.let { "${formatSpeed(it)} m/s" } ?: "—"))
        add("Height" to (readout.heightCm?.let { "${formatHeightCm(it)} cm" } ?: "—"))
        add("Average" to (lift?.let { "${formatSpeed(it.averageMs)} m/s" } ?: "—"))
        add("Peak (approx.)" to (lift?.let { "${formatSpeed(it.peakMs)} m/s" } ?: "—"))
        if (meanPowerWatts.isNotEmpty()) {
            add("Average power" to (if (lift != null && powerWatts != null) PowerFormatter.format(powerWatts * lift.powerShare) else "—"))
        }
        add("ROM" to (lift?.let { "%.0f cm".format(it.romCm) } ?: "—"))
        if (hasLowering) add("Lowering" to (readout.loweringMs?.let(::loweringTime) ?: "—"))
    }
}

/** The painter for the result on screen. */
@Composable
internal fun rememberOverlayPainter(uiState: BarPathCaptureUiState, reps: List<RepMetrics>, showNumbers: Boolean, showLabel: Boolean): OverlayPainter {
    val context = LocalContext.current
    val fonts = remember(context) { overlayFonts(context) }
    val meanPowerWatts = remember(uiState.repResults, uiState.hasWeight) {
        if (!uiState.hasWeight) emptyMap()
        else uiState.repResults.mapNotNull { rep -> rep.analysis.metrics?.let { it.liftOffMs to rep.analysis.meanPowerWatts } }.toMap()
    }
    val whole = OverlayScene(
        samples = uiState.trackedSamples, reps = reps,
        videoWidthPx = uiState.videoWidthPx, videoHeightPx = uiState.videoHeightPx,
        level = uiState.confidence?.level ?: ConfidenceLevel.GREEN, colorBySpeed = uiState.pathColorBySpeed,
        showNumbers = true, numbersPlace = NumbersPlace.TOP_LEFT, label = uiState.resultLabel, prLabel = uiState.prLabel,
        liftArgb = LocalVideoAccent.current.toArgb(), loweringArgb = VideoColors.Orange.toArgb(),
        meanPowerWatts = meanPowerWatts
    )
    // With label and numbers, also when they are hidden: it's one place per video.
    val plateRadiusPx = uiState.plateRadiusPx()
    val automaticPlace = remember(
        whole.samples, reps, whole.videoWidthPx, whole.videoHeightPx, whole.level, whole.label, whole.prLabel, meanPowerWatts, plateRadiusPx, fonts
    ) { OverlayPainter(whole, fonts).automaticPlace(plateRadiusPx) }
    val scene = whole.copy(
        showNumbers = showNumbers, numbersPlace = uiState.numbersPlace ?: automaticPlace,
        label = whole.label.takeIf { showLabel }, prLabel = whole.prLabel.takeIf { showLabel }
    )
    return remember(scene, fonts) { OverlayPainter(scene, fonts) }
}

private fun overlayFonts(context: Context) = OverlayFonts(
    text = runCatching { ResourcesCompat.getFont(context, R.font.chakra_petch_bold) }.getOrNull(),
    display = runCatching { ResourcesCompat.getFont(context, R.font.bangers_regular) }.getOrNull(),
)
