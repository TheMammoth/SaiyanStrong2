package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.presentation.components.burstPath
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.MangaColors
import com.saiyanstrong.presentation.theme.SaiyanType

private val PLOT_HEIGHT = 110.dp
private val PLOT_END = 10.dp

/** A line across with its number. */
private class ChartLine(val value: Double, val number: TextLayoutResult)

/**
 * Height on top, speed below: two charts, one time line. The moving line follows [positionMs]; it's read while
 * drawing and has its own layer, so with a playing video nothing else is drawn again.
 */
@Composable
internal fun HeightVelocityCharts(reps: List<RepMetrics>, estimated: Boolean, positionMs: (() -> Long)?, modifier: Modifier = Modifier) {
    val time = remember(reps) { chartTimeRange(reps) } ?: return
    val measurer = rememberTextMeasurer()
    val small = SaiyanType.Small
    val density = LocalDensity.current
    fun linesOf(values: List<Double>, format: (Double) -> String) = chartLines(values).map { ChartLine(it, measurer.measure(format(it), small)) }
    val heights = remember(reps, density) { linesOf(reps.flatMap { r -> r.series.map { it.heightM * 100 } }, ::formatHeightCm) }
    val speeds = remember(reps, density) { linesOf(reps.flatMap { r -> r.series.map { it.velocityMs } }, ::formatSpeed) }
    val gutter = with(density) { (heights + speeds).maxOf { it.number.size.width }.toDp() } + 8.dp
    val colors = LocalManga.current
    Column(modifier.fillMaxWidth()) {
        ChartTitle("Height, cm", estimated)
        Chart(reps, time, heights, gutter, upAndDown = false, positionMs) { it.heightM * 100 }
        Spacer(Modifier.height(10.dp))
        ChartTitle("Speed, m/s", estimated)
        Chart(reps, time, speeds, gutter, upAndDown = true, positionMs) { it.velocityMs }
        Row(Modifier.fillMaxWidth().padding(start = gutter, end = PLOT_END)) {
            Text("0", style = small, color = colors.muted)
            Text("Time, seconds", style = small, color = colors.muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text("%.1f".format((time.last - time.first) / 1000.0), style = small, color = colors.muted)
        }
    }
}

@Composable
private fun ChartTitle(text: String, estimated: Boolean) = Text(
    if (estimated) "$text, est." else text, style = SaiyanType.Small.copy(fontWeight = FontWeight.Bold), color = LocalManga.current.ink,
    modifier = Modifier.padding(bottom = 4.dp)
)

@Composable
private fun Chart(
    reps: List<RepMetrics>,
    time: LongRange,
    lines: List<ChartLine>,
    gutter: Dp,
    upAndDown: Boolean,
    positionMs: (() -> Long)?,
    value: (SeriesPoint) -> Double,
) {
    val colors = LocalManga.current
    val measurer = rememberTextMeasurer()
    val textHeight = with(LocalDensity.current) { lines.first().number.size.height.toDp() }
    // "down" needs its place too when the zero line is the lowest one.
    val bottom = if (upAndDown) textHeight + 2.dp else textHeight / 2
    Box(Modifier.fillMaxWidth().height(PLOT_HEIGHT + textHeight / 2 + bottom)) {
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val left = gutter.toPx()
                val right = size.width - PLOT_END.toPx()
                val top = textHeight.toPx() / 2
                val plotHeight = size.height - top - bottom.toPx()
                val range = chartValueRange(reps.flatMap { rep -> rep.series.map(value) } + lines.map { it.value })
                fun x(tMs: Long) = left + (tMs - time.first).toFloat() / (time.last - time.first) * (right - left)
                fun y(v: Double) = (top + plotHeight * (1 - (v - range.start) / (range.endInclusive - range.start))).toFloat()
                val curves = chartSeries(reps).filter { it.size >= 2 }.map { series ->
                    Path().apply { series.forEachIndexed { i, p -> if (i == 0) moveTo(x(p.tMs), y(value(p))) else lineTo(x(p.tMs), y(value(p))) } }
                }
                val points = reps.flatMap { rep ->
                    chartPoints(rep).mapNotNull { (shape, point) ->
                        markerSample(point, rep.series)?.let { shape to Offset(x(it.tMs), y(value(it))) }
                    }
                }
                val up = if (upAndDown) measurer.measure("up", SaiyanType.Small) else null
                val down = if (upAndDown) measurer.measure("down", SaiyanType.Small) else null
                onDrawBehind {
                    lines.forEach { line ->
                        val lineY = y(line.value)
                        drawLine(colors.muted, Offset(left, lineY), Offset(right, lineY), if (line.value == 0.0) 2.dp.toPx() else 1.dp.toPx())
                        drawText(line.number, colors.muted, Offset(left - 6.dp.toPx() - line.number.size.width, lineY - line.number.size.height / 2f))
                    }
                    up?.let { drawText(it, colors.muted, Offset(left + 2.dp.toPx(), y(0.0) - it.size.height - 1.dp.toPx())) }
                    down?.let { drawText(it, colors.muted, Offset(left + 2.dp.toPx(), y(0.0) + 1.dp.toPx())) }
                    curves.forEach { drawPath(it, colors.ink, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round)) }
                    points.forEach { (shape, at) -> drawChartShape(shape, at, colors) }
                }
            }
        )
        if (positionMs != null) Canvas(Modifier.matchParentSize().graphicsLayer()) {
            val now = positionMs()
            if (now in time) {
                val left = gutter.toPx()
                val x = left + (now - time.first).toFloat() / (time.last - time.first) * (size.width - PLOT_END.toPx() - left)
                drawLine(colors.red, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
            }
        }
    }
}

/** White dot, red star, white square, each with an edge so it stands out on the line. */
internal fun DrawScope.drawChartShape(shape: ChartShape, at: Offset, colors: MangaColors) {
    val edge = 2.dp.toPx()
    when (shape) {
        ChartShape.FASTEST -> {
            drawCircle(colors.panel, 6.dp.toPx() + edge, at)
            drawCircle(colors.ink, 6.dp.toPx(), at)
        }
        ChartShape.SLOWED_DOWN -> {
            val star = Size(22.dp.toPx(), 22.dp.toPx())
            translate(at.x - star.width / 2, at.y - star.height / 2) {
                val path = burstPath(star, points = 10)
                drawPath(path, colors.red)
                drawPath(path, colors.ink, style = Stroke(1.5.dp.toPx()))
            }
        }
        ChartShape.FAST_AGAIN -> {
            val half = 5.dp.toPx()
            drawRect(colors.panel, at - Offset(half + edge, half + edge), Size(2 * (half + edge), 2 * (half + edge)))
            drawRect(colors.ink, at - Offset(half, half), Size(2 * half, 2 * half))
        }
    }
}

/** What the shapes on the charts mean, with their numbers. */
@Composable
internal fun ChartWords(words: List<Pair<ChartShape?, String>>, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        words.forEach { (shape, text) ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (shape != null) Canvas(Modifier.size(24.dp)) { drawChartShape(shape, center, colors) }
                Text(text, style = SaiyanType.Small, color = colors.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}
