package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.burstPath
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.halftonePath
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Time window for the charts. */
internal enum class ChartRange(val label: String, val days: Int?) {
    THREE_MONTHS("3 months", 90), YEAR("1 year", 365), ALL("All", null)
}

/** The points inside [range] (all of them for [ChartRange.ALL]). */
internal fun filterRange(points: List<ChartPoint>, range: ChartRange, nowMs: Long): List<ChartPoint> {
    val days = range.days ?: return points
    val from = nowMs - days * 86_400_000L
    return points.filter { it.dateMs >= from }
}

/** Index of the point whose x is closest to [tapX], or null when there are none. */
internal fun nearestPointIndex(xs: List<Float>, tapX: Float): Int? =
    xs.indices.minByOrNull { kotlin.math.abs(xs[it] - tapX) }

/** The Charts tab as items of the exercise page. */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.chartItems(
    uiState: ExerciseDetailUiState, speedE1rm: SpeedE1rmUi?, weakPoint: WeakPointUi?,
    range: ChartRange, onRange: (ChartRange) -> Unit, nowMs: Long, onOpenExercise: (Int) -> Unit
) {
    if (uiState.e1RmChart.size >= 2) {
        item(key = "range") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartRange.entries.forEach { r -> SaiyanChip(r.label, range == r, { onRange(r) }) }
            }
        }
        item(key = "chart 1RM") { ChartCard("Best set (est. 1RM, kg)", filterRange(uiState.e1RmChart, range, nowMs)) }
        item(key = "chart weight") { ChartCard("Best set (max weight, kg)", filterRange(uiState.weightChart, range, nowMs)) }
        item(key = "chart volume") { ChartCard("Session volume (kg)", filterRange(uiState.volumeChart, range, nowMs)) }
        if (uiState.velocityChart.size >= 2) {
            item(key = "chart speed") { ChartCard("Bar speed (mean velocity, m/s)", filterRange(uiState.velocityChart, range, nowMs), decimals = 2) }
        }
    } else item(key = "no charts") {
        EmptyTabPanel(
            if (speedE1rm == null && weakPoint == null) "Log this lift in at least two sessions to unlock charts."
            else "Log this lift in at least two sessions to unlock the other charts."
        )
    }
    speedE1rm?.let { item(key = "speed 1RM") { SpeedE1rmCard(it) } }
    weakPoint?.let { item(key = "weak point") { WeakPointCard(it, onOpenExercise) } }
}

@Composable
internal fun ChartCard(title: String, points: List<ChartPoint>, decimals: Int = 1) {
    val colors = LocalManga.current
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val fmt = "%.${decimals}f"
    Column(Modifier.fillMaxWidth().cutBox(title, colors.panel, colors.ink).padding(14.dp)) {
        Text(title, style = SaiyanType.Heading, color = colors.ink)
        if (points.isNotEmpty()) {
            val shown = selected?.let { points.getOrNull(it) }
            Text(
                shown?.let { "${shortDate(it.dateMs)}: ${fmt.format(it.value)}" } ?: "Peak ${fmt.format(points.maxOf { it.value })}",
                style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = colors.ink
            )
        }
        if (points.size < 2) {
            Text("Not enough sessions in this range.", style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(vertical = 24.dp))
            return@Column
        }
        DetailLineChart(
            points = points,
            selectedIndex = selected,
            onSelect = { selected = if (selected == it) null else it },
            modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 10.dp)
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(shortDate(points.first().dateMs), style = SaiyanType.Small, color = colors.muted)
            Text(shortDate(points.last().dateMs), style = SaiyanType.Small, color = colors.muted)
        }
        Text("Tap a point", style = SaiyanType.Small, color = colors.muted)
    }
}

/** A black line with dots under it and a red star on the best point (the first, if there are more). */
@Composable
private fun DetailLineChart(
    points: List<ChartPoint>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalManga.current
    val xs = remember { ArrayList<Float>() } // point x positions from the last draw, for taps
    Spacer(
        modifier.pointerInput(points) {
            detectTapGestures { tap -> nearestPointIndex(xs, tap.x)?.let(onSelect) }
        }.drawWithCache {
            val side = STAR_DP.dp.toPx() / 2
            val lowest = points.minOf { it.value }
            val highest = points.maxOf { it.value }
            val range = (highest - lowest).takeIf { it > 0.0 } ?: 1.0
            val firstDate = points.first().dateMs
            val dateRange = (points.last().dateMs - firstDate).takeIf { it > 0 } ?: 1L
            val top = side
            val bottom = size.height * 0.9f
            // Room for half a star at both ends.
            val spots = points.map { point ->
                Offset(
                    x = side + ((point.dateMs - firstDate).toFloat() / dateRange) * (size.width - 2 * side),
                    y = bottom - ((point.value - lowest) / range).toFloat() * (bottom - top)
                )
            }
            xs.clear(); xs.addAll(spots.map { it.x })
            val line = Path().apply { spots.forEachIndexed { i, spot -> if (i == 0) moveTo(spot.x, spot.y) else lineTo(spot.x, spot.y) } }
            val under = Path().apply { addPath(line); lineTo(spots.last().x, size.height); lineTo(spots.first().x, size.height); close() }
            val dots = halftonePath(size, 8.dp.toPx(), 1.2.dp.toPx())
            val best = spots[points.indexOfFirst { it.value == highest }]
            val star = burstPath(Size(2 * side, 2 * side), inset = 1.dp.toPx(), points = 10)
            onDrawBehind {
                repeat(4) { i ->
                    val y = top + (size.height - top) * i / 3f
                    drawLine(colors.muted, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
                clipPath(under) { drawPath(dots, colors.ink) }
                drawPath(line, colors.ink, style = Stroke(4.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
                spots.forEach {
                    drawCircle(colors.ink, 5.dp.toPx(), it)
                    drawCircle(colors.panel, 2.5.dp.toPx(), it)
                }
                translate(best.x - side, best.y - side) {
                    drawPath(star, colors.red)
                    drawPath(star, colors.ink, style = Stroke(2.dp.toPx()))
                }
                selectedIndex?.let { spots.getOrNull(it) }?.let {
                    drawLine(colors.ink, Offset(it.x, 0f), Offset(it.x, size.height), strokeWidth = 2.dp.toPx())
                    drawCircle(colors.ink, 8.dp.toPx(), it)
                    drawCircle(colors.panel, 4.dp.toPx(), it)
                }
            }
        }
    )
}

private const val STAR_DP = 24

private fun shortDate(dateMs: Long): String = SimpleDateFormat("d MMM yy", Locale.getDefault()).format(Date(dateMs))
