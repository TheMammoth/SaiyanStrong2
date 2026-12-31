package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.VideoColors
import kotlin.math.abs

/** The colours of clip A and clip B, the same on the videos and in the chart. */
internal val DuoColorA = VideoColors.Gold
internal val DuoColorB = VideoColors.Orange

private val PLOT_HEIGHT = 180.dp
/** Room for the letter at the end of a line. */
private val LETTER_ROOM = 24.dp

/** A is a full line, B a dashed one, so nobody needs the colour. */
private fun Density.duoLine(dashed: Boolean) = Stroke(
    3.dp.toPx(), join = StrokeJoin.Round, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())) else null
)

/** Who is who: the line of the chart with the name. */
@Composable
internal fun DuoNames(labelA: String, labelB: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(Triple(labelA, DuoColorA, false), Triple(labelB, DuoColorB, true)).forEach { (label, color, dashed) ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.width(36.dp).height(12.dp)) {
                    drawPath(Path().apply { moveTo(0f, center.y); lineTo(size.width, center.y) }, color, style = duoLine(dashed))
                }
                Text(label, style = ZudonType.Body, color = LocalManga.current.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Speed by bar height of both lifts, from lift-off to the top. It doesn't move with the videos. */
@Composable
internal fun SpeedByHeightChart(repA: RepMetrics, repB: RepMetrics, estimated: Boolean, modifier: Modifier = Modifier) {
    val seriesA = remember(repA) { velocityHeightSeries(repA) }
    val seriesB = remember(repB) { velocityHeightSeries(repB) }
    if (seriesA.size < 2 && seriesB.size < 2) return
    val colors = LocalManga.current
    val measurer = rememberTextMeasurer()
    val small = ZudonType.Small
    val bold = small.copy(fontWeight = FontWeight.Bold)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (estimated) "Speed, m/s, est." else "Speed, m/s", style = bold, color = colors.ink)
        Spacer(
            Modifier.fillMaxWidth().height(PLOT_HEIGHT).drawWithCache {
                val all = seriesA + seriesB
                val speeds = chartLines(all.map { it.second.coerceAtLeast(0.0) }).map { it to measurer.measure(formatSpeed(it), small) }
                val heights = chartLines(all.map { it.first }).map { it to measurer.measure(formatHeightCm(it), small) }
                val textHeight = speeds.first().second.size.height
                val left = speeds.maxOf { it.second.size.width } + 8.dp.toPx()
                val right = size.width - LETTER_ROOM.toPx()
                val top = textHeight / 2f
                val bottom = size.height - textHeight - 4.dp.toPx()
                val lowest = heights.first().first
                fun x(heightCm: Double) = (left + (heightCm - lowest) / (heights.last().first - lowest) * (right - left)).toFloat()
                fun y(speedMs: Double) = (bottom - speedMs.coerceAtLeast(0.0) / speeds.last().first * (bottom - top)).toFloat()
                val lines = listOf(Triple(seriesA, DuoColorA, "A"), Triple(seriesB, DuoColorB, "B")).filter { it.first.size >= 2 }
                    .map { (series, color, letter) ->
                        val path = Path().apply { series.forEachIndexed { i, (h, v) -> if (i == 0) moveTo(x(h), y(v)) else lineTo(x(h), y(v)) } }
                        DuoLine(path, color, letter == "B", measurer.measure(letter, bold), Offset(x(series.last().first), y(series.last().second)))
                    }
                val letterWidth = lines.maxOf { it.letter.size.width } + 6.dp.toPx()
                val isCrowded = lines.size == 2 && abs(lines[0].end.x - lines[1].end.x) < letterWidth
                val letterYs = if (isCrowded) keptApart(lines[0].end.y, lines[1].end.y, textHeight.toFloat()).toList() else lines.map { it.end.y }
                onDrawBehind {
                    speeds.forEach { (speed, number) ->
                        drawLine(colors.muted, Offset(left, y(speed)), Offset(right, y(speed)), if (speed == 0.0) 2.dp.toPx() else 1.dp.toPx())
                        drawText(number, colors.muted, Offset(left - 6.dp.toPx() - number.size.width, y(speed) - number.size.height / 2f))
                    }
                    heights.forEach { (heightCm, number) ->
                        drawLine(colors.muted, Offset(x(heightCm), bottom), Offset(x(heightCm), bottom + 4.dp.toPx()), 2.dp.toPx())
                        drawText(number, colors.muted, Offset(x(heightCm) - number.size.width / 2f, bottom + 4.dp.toPx()))
                    }
                    lines.forEachIndexed { i, line ->
                        drawPath(line.path, line.color, style = duoLine(line.dashed))
                        drawText(line.letter, line.color, Offset(line.end.x + 5.dp.toPx(), letterYs[i] - line.letter.size.height / 2f))
                    }
                }
            }
        )
        Text("Bar height, cm", style = small, color = colors.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

private class DuoLine(val path: Path, val color: Color, val dashed: Boolean, val letter: TextLayoutResult, val end: Offset)

/** [a] and [b], moved away from each other when they are closer than [distance]. */
internal fun keptApart(a: Float, b: Float, distance: Float): Pair<Float, Float> {
    if (abs(a - b) >= distance) return a to b
    val middle = (a + b) / 2
    val half = distance / 2
    return if (a <= b) middle - half to middle + half else middle + half to middle - half
}

/** A, B and B − A. The difference is never coloured: more isn't always better. */
@Composable
internal fun DuoTable(rows: List<DuoDeltaRow>, estimated: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val bold = ZudonType.Small.copy(fontWeight = FontWeight.Bold)
    val bigText = isBigText()
    MangaPanel("compare table", modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!bigText) Spacer(Modifier.weight(1.3f))
                Text("A", style = bold, color = DuoColorA, modifier = Modifier.weight(1f))
                Text("B", style = bold, color = DuoColorB, modifier = Modifier.weight(1f))
                Text("B − A", style = bold, color = colors.ink, modifier = Modifier.weight(1f))
            }
            rows.forEach { row ->
                // With big text the name gets its own line.
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bigText) Text(row.label, style = ZudonType.Small, color = colors.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!bigText) Text(row.label, style = ZudonType.Small, color = colors.muted, modifier = Modifier.weight(1.3f))
                        Text(row.a, style = ZudonType.Small, color = colors.ink, modifier = Modifier.weight(1f))
                        Text(row.b, style = ZudonType.Small, color = colors.ink, modifier = Modifier.weight(1f))
                        Text(row.delta, style = bold, color = colors.ink, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (estimated) Text("est.: the phone moved a little in at least one clip.", style = ZudonType.Small, color = colors.ink)
        }
    }
}

@Preview(name = "Compare", widthDp = 360)
@Preview(name = "Small phone, big text", widthDp = 320, fontScale = 1.5f)
@Preview(name = "On its side", widthDp = 640)
@Composable
private fun DuoPreview() = ZudonTheme {
    AlwaysNight {
        val a = previewRep(1, 0, 0.41).analysis.metrics!!
        val b = previewRep(2, 4000, 0.37).analysis.metrics!!.let { it.copy(series = it.series.map { p -> p.copy(velocityMs = p.velocityMs * 0.8) }) }
        Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DuoNames("A · Deadlift (Barbell) · 200 kg · Rep 1", "B · Rep 2")
            SpeedByHeightChart(a, b, estimated = true)
            DuoTable(duoDeltas(a, b, ConfidenceLevel.AMBER, ConfidenceLevel.GREEN), estimated = true)
        }
    }
}
