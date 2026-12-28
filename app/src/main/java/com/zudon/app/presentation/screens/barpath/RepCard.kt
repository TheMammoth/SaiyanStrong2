package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.TrackedFrame
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.ShareCardPage
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.VideoColors
import com.zudon.app.util.PowerFormatter
import com.zudon.app.util.WeightFormatter
import java.text.DateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** The size of the picture: 9:16, for stories. A page of 360 × 640 dp, see [ShareCardPage]. */
internal const val REP_CARD_WIDTH_PX = 1080
internal const val REP_CARD_HEIGHT_PX = 1920

/** Everything on the rep card. The average is the app's mean speed of the way up, not "propulsive velocity". */
data class RepCardData(
    val frames: List<TrackedFrame>,
    val exerciseName: String,
    val weightKg: Double,
    val meanVelocityMps: Double,
    val peakVelocityMps: Double,
    val romMeters: Double,
    val tutSeconds: Double,
    /** When the video was analysed. */
    val dateMs: Long,
    /** Detail metrics from the video pipeline; adds the height of the peak and the sticking point. */
    val metrics: RepMetrics? = null,
    /** RED: the card shows the path with "—" for every number. */
    val confidenceLevel: ConfidenceLevel = ConfidenceLevel.GREEN,
    /** Path coloured by the same speed colours as the video (false = one colour). */
    val colorBySpeed: Boolean = true,
    /** null = no weight, so no power. */
    val meanPowerWatts: Double? = null,
    /** Which rep of the set; null = the set has only one. */
    val repNumber: Int? = null,
)

/** The card's horsepower and the line under it; null when it's hidden. */
internal fun repCardPower(data: RepCardData): Pair<String, String>? {
    val watts = data.meanPowerWatts?.takeIf { data.confidenceLevel != ConfidenceLevel.RED } ?: return null
    return PowerFormatter.format(watts, estimated = data.confidenceLevel == ConfidenceLevel.AMBER) to
        "${PowerFormatter.formatWatts(watts)} average power"
}

/** The numbers on the card: (name, value, unit). Four; more with detail metrics. Without a sticking point there is no box for it. */
internal fun repCardCells(data: RepCardData): List<Triple<String, String, String>> {
    if (data.confidenceLevel == ConfidenceLevel.RED) {
        return listOf("Average speed", "Peak speed (about)", "Range of motion", "Time under tension")
            .map { Triple(it, "—", "phone moved") }
    }
    val base = listOf(
        Triple("Average speed", formatSpeed(data.meanVelocityMps), "m/s"),
        Triple("Peak speed (about)", formatSpeed(data.peakVelocityMps), "m/s"),
        Triple("Range of motion", formatHeightCm(data.romMeters * 100), "cm"),
        Triple("Time under tension", "%.1f".format(data.tutSeconds), "s")
    )
    val m = data.metrics
    val cells = if (m == null) base else base + listOfNotNull(
        Triple("Peak at height", formatHeightCm(m.peakVelocity.heightCm), "cm"),
        m.stickingPoint?.let { Triple("Sticking point", formatHeightCm(it.heightCm), "cm · ${formatSpeed(it.velocityMs)} m/s") },
    )
    // AMBER: every number is an estimate.
    return if (data.confidenceLevel == ConfidenceLevel.AMBER) cells.map { (n, v, u) -> Triple(n, v, "$u · est.") } else cells
}

/** "200 kg · Rep 3"; each only when there is one. */
internal fun repCardLine(data: RepCardData): String =
    listOfNotNull(data.weightKg.takeIf { it > 0.0 }?.let(WeightFormatter::format), data.repNumber?.let { "Rep $it" }).joinToString(" · ")

/** The rep card: light like the other share cards, with the path in a black panel so its colours stay easy to see. */
@Composable
internal fun RepShareCard(data: RepCardData) = ShareCardPage {
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (data.exerciseName.isNotBlank()) FitText(data.exerciseName.uppercase(), ZudonType.Display, colors.ink, Modifier.fillMaxWidth(), maxLines = 2)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FitText(repCardLine(data), ZudonType.Title, colors.ink, Modifier.weight(1f))
            Text(DateFormat.getDateInstance(DateFormat.LONG).format(Date(data.dateMs)), style = ZudonType.Small, color = colors.muted)
        }
        // A bar path is high and narrow, so it stands next to the numbers.
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AlwaysNight { PathPanel(data, Modifier.weight(0.8f).fillMaxHeight()) }
            Column(Modifier.weight(1.2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repCardCells(data).forEach { (name, value, unit) -> NumberBox(name, value, unit, Modifier.fillMaxWidth().weight(1f)) }
            }
        }
        repCardPower(data)?.let { (horsepower, watts) ->
            Column(Modifier.fillMaxWidth().cutBox("card power", colors.ink, colors.ink).padding(horizontal = 14.dp, vertical = 8.dp)) {
                FitText(horsepower, ZudonType.Display, colors.onInk, Modifier.fillMaxWidth(), centered = true)
                Text(watts, style = ZudonType.Body, color = colors.onInk, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Text("Tracked with ZUDON", style = ZudonType.Heading, color = colors.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun NumberBox(name: String, value: String, unit: String, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.cutBox(name, colors.panel, colors.ink, 2.dp, inkRoom = InkRoom.Tight).padding(start = 12.dp, end = 10.dp), verticalArrangement = Arrangement.Center) {
        Text(name, style = ZudonType.Small, color = colors.muted, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, style = ZudonType.Title, color = colors.ink, maxLines = 1, modifier = Modifier.alignByBaseline())
            Text(unit, style = ZudonType.Small, color = colors.ink, maxLines = 1, modifier = Modifier.alignByBaseline())
        }
    }
}

/** The path in its speed colours, with the fastest and the sticking point. */
@Composable
private fun PathPanel(data: RepCardData, modifier: Modifier) {
    val colors = LocalManga.current
    val stickingIndex = stickingFrameIndex(data.frames, data.metrics)
    Column(modifier.cutBox("card path", colors.paper, colors.ink, ink = BoxInk.CLEAN).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Canvas(Modifier.fillMaxSize()) {
                val frames = data.frames
                val bounds = boundsOf(frames) ?: return@Canvas
                // Room for the thick line and the two points.
                val edge = 12.dp.toPx()
                val transform = fitTransform(bounds, edge, edge, size.width - 2 * edge, size.height - 2 * edge)
                val points = frames.map { frame -> transform.map(frame.xPx.toFloat(), frame.yPx.toFloat()).let { (x, y) -> Offset(x, y) } }
                val whole = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
                drawPath(whole, VideoColors.Light, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val peak = frames.maxOf { abs(it.velocityMps) }
                val bySpeed = data.colorBySpeed && data.confidenceLevel != ConfidenceLevel.RED
                for (i in 1 until points.size) {
                    val color = if (bySpeed) Color(speedColorArgb(frames[i].velocityMps, peak)) else VideoColors.Gold
                    drawLine(color, points[i - 1], points[i], strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                }
                frames.indices.maxByOrNull { frames[it].velocityMps }?.let { drawChartShape(ChartShape.FASTEST, points[it], colors) }
                stickingIndex?.let { drawChartShape(ChartShape.SLOWED_DOWN, points[it], colors) }
            }
        }
        ChartWords(listOfNotNull(ChartShape.FASTEST to "Fastest", (ChartShape.SLOWED_DOWN to "Sticking point").takeIf { stickingIndex != null }))
    }
}

private fun previewCard(level: ConfidenceLevel): RepCardData {
    val rep = previewRep(1, 0, 0.27)
    val frames = (0..60).map { i -> TrackedFrame(i * 33L, 300 + 14 * sin(PI * i / 30), 900.0 - 9 * i, 0.3 + 0.25 * sin(PI * i / 20)) }
    return RepCardData(
        frames, "Deadlift (Barbell)", 250.0, 0.27, 0.39, 0.58, 2.1, 1_700_000_000_000, metrics = rep.analysis.metrics,
        confidenceLevel = level, meanPowerWatts = 662.0, repNumber = 3
    )
}

@Preview(name = "Rep card", widthDp = 360, heightDp = 640)
@Composable
private fun RepCardPreview() = ZudonTheme { RepShareCard(previewCard(ConfidenceLevel.AMBER)) }

@Preview(name = "Rep card, no sticking point", widthDp = 360, heightDp = 640)
@Composable
private fun RepCardNoStickingPointPreview() = ZudonTheme {
    RepShareCard(previewCard(ConfidenceLevel.GREEN).let { it.copy(metrics = it.metrics?.copy(stickingPoint = null)) })
}

@Preview(name = "Rep card, path only", widthDp = 360, heightDp = 640)
@Composable
private fun RepCardPathOnlyPreview() = ZudonTheme { RepShareCard(previewCard(ConfidenceLevel.RED)) }

// ── Pure, unit-testable geometry ─────────────────────────────────────────────────────────────

internal data class FloatRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
}

internal class RepCardTransform(val scale: Float, val originX: Float, val originY: Float) {
    fun map(x: Float, y: Float): Pair<Float, Float> = (x * scale + originX) to (y * scale + originY)
}

/** Bounding box of the tracked centroids, or null if there are none. */
internal fun boundsOf(frames: List<TrackedFrame>): FloatRect? {
    if (frames.isEmpty()) return null
    var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
    for (f in frames) {
        val x = f.xPx.toFloat(); val y = f.yPx.toFloat()
        if (x < minX) minX = x; if (x > maxX) maxX = x
        if (y < minY) minY = y; if (y > maxY) maxY = y
    }
    return FloatRect(minX, minY, maxX, maxY)
}

/** Aspect-preserving, centered fit of [src] into the dst rect — the transform mapping a source
 * point into the destination. Guards against a zero-size source (a perfectly still marker). */
internal fun fitTransform(src: FloatRect, dstLeft: Float, dstTop: Float, dstWidth: Float, dstHeight: Float): RepCardTransform {
    val srcW = src.width.takeIf { it > 0f } ?: 1f
    val srcH = src.height.takeIf { it > 0f } ?: 1f
    val scale = min(dstWidth / srcW, dstHeight / srcH)
    val scaledW = srcW * scale
    val scaledH = srcH * scale
    val originX = dstLeft + (dstWidth - scaledW) / 2f - src.left * scale
    val originY = dstTop + (dstHeight - scaledH) / 2f - src.top * scale
    return RepCardTransform(scale, originX, originY)
}
