package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.ScouterGreen
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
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

@Composable
internal fun ChartsTab(uiState: ExerciseDetailUiState, speedE1rm: SpeedE1rmUi?, weakPoint: WeakPointUi?, onOpenExercise: (Int) -> Unit) {
    var range by remember { mutableStateOf(ChartRange.ALL) }
    val nowMs = remember { System.currentTimeMillis() }
    val hasCharts = uiState.e1RmChart.size >= 2
    if (!hasCharts && speedE1rm == null && weakPoint == null) {
        EmptyTabMessage("Log this lift in at least two sessions to unlock charts.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        speedE1rm?.let { item { SpeedE1rmCard(it) } }
        weakPoint?.let { item { WeakPointCard(it, onOpenExercise) } }
        if (!hasCharts) {
            item { Text("Log this lift in at least two sessions to unlock the other charts.", style = SaiyanType.Small, color = TextMuted) }
            return@LazyColumn
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartRange.entries.forEach { r -> SaiyanChip(r.label, range == r, { range = r }) }
            }
        }
        item { ChartCard("Best set (est. 1RM, kg)", filterRange(uiState.e1RmChart, range, nowMs)) }
        item { ChartCard("Best set (max weight, kg)", filterRange(uiState.weightChart, range, nowMs)) }
        item { ChartCard("Session volume (kg)", filterRange(uiState.volumeChart, range, nowMs)) }
        if (uiState.velocityChart.size >= 2) {
            item { ChartCard("Bar speed (mean velocity, m/s)", filterRange(uiState.velocityChart, range, nowMs), decimals = 2) }
        }
    }
}

@Composable
private fun ChartCard(title: String, points: List<ChartPoint>, decimals: Int = 1) {
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val fmt = "%.${decimals}f"
    Column(
        Modifier.fillMaxWidth()
            .background(Armor, ArmorShapeSmall)
            .border(1.dp, Hairline, ArmorShapeSmall)
            .padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = SaiyanType.Small.copy(fontWeight = FontWeight.SemiBold), color = TextMuted, modifier = Modifier.weight(1f))
            if (points.isNotEmpty()) {
                val shown = selected?.let { points.getOrNull(it) }
                Text(
                    shown?.let { "${shortDate(it.dateMs)}: ${fmt.format(it.value)}" } ?: "Peak ${fmt.format(points.maxOf { it.value })}",
                    style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = if (shown != null) LocalSaiyanAccent.current else ScouterGreen
                )
            }
        }
        if (points.size < 2) {
            Text("Not enough sessions in this range.", style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(vertical = 24.dp))
            return@Column
        }
        DetailLineChart(
            points = points,
            selectedIndex = selected,
            onSelect = { selected = if (selected == it) null else it },
            modifier = Modifier.fillMaxWidth().height(140.dp).padding(top = 10.dp)
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(shortDate(points.first().dateMs), style = SaiyanType.Small, color = TextMuted)
            Text("Tap a point", style = SaiyanType.Small, color = TextMuted)
            Text(shortDate(points.last().dateMs), style = SaiyanType.Small, color = TextMuted)
        }
    }
}

@Composable
private fun DetailLineChart(
    points: List<ChartPoint>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val line = ScouterGreen
    val grid = TextHigh.copy(alpha = 0.15f)
    val accent = LocalSaiyanAccent.current
    val xs = remember { ArrayList<Float>() } // point x positions from the last draw, for taps
    Canvas(
        modifier = modifier.pointerInput(points) {
            detectTapGestures { tap -> nearestPointIndex(xs, tap.x)?.let(onSelect) }
        }
    ) {
        val minVal = points.minOf { it.value }
        val maxVal = points.maxOf { it.value }
        val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
        val minDate = points.first().dateMs
        val dateRange = (points.last().dateMs - minDate).takeIf { it > 0 } ?: 1L

        repeat(4) { i ->
            val y = size.height * (i / 3f)
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        val pts = points.map { point ->
            Offset(
                x = ((point.dateMs - minDate).toFloat() / dateRange) * size.width,
                y = size.height * (1f - ((point.value - minVal) / range).toFloat() * 0.85f - 0.075f)
            )
        }
        xs.clear(); xs.addAll(pts.map { it.x })
        val fill = Path().apply {
            moveTo(pts.first().x, size.height)
            pts.forEach { lineTo(it.x, it.y) }
            lineTo(pts.last().x, size.height)
            close()
        }
        drawPath(fill, line.copy(alpha = 0.12f), style = Fill)
        for (i in 0 until pts.size - 1) drawLine(line, pts[i], pts[i + 1], strokeWidth = 2.dp.toPx())
        pts.forEach { drawCircle(line, 3.dp.toPx(), it) }
        selectedIndex?.let { pts.getOrNull(it) }?.let { p ->
            drawLine(accent.copy(alpha = 0.6f), Offset(p.x, 0f), Offset(p.x, size.height), strokeWidth = 1.dp.toPx())
            drawCircle(accent, 6.dp.toPx(), p)
        }
    }
}

private fun shortDate(dateMs: Long): String = SimpleDateFormat("d MMM yy", Locale.getDefault()).format(Date(dateMs))
