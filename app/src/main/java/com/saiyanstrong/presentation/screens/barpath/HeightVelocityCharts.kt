package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.LocalVideoAccent
import com.saiyanstrong.presentation.theme.VideoColors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.SeriesPoint
import com.saiyanstrong.domain.model.VelocityAtHeight
import com.saiyanstrong.presentation.theme.PowerAmber
import kotlin.math.abs

/** Shared time axis of the stacked charts: first to last series sample over all reps (ms). */
internal fun chartTimeRange(reps: List<RepMetrics>): LongRange? {
    val times = reps.flatMap { it.series }.map { it.tMs }
    if (times.size < 2) return null
    val first = times.min()
    val last = times.max()
    return if (last > first) first..last else null
}

/** The series sample a marker belongs to (same time, else nearest) — markers are drawn on it. */
internal fun markerSample(point: VelocityAtHeight, series: List<SeriesPoint>): SeriesPoint? =
    if (point.tMs < 0) null else series.minByOrNull { abs(it.tMs - point.tMs) }

/** What is drawn of each rep's series: only until the next rep's series starts, or two lines run next to each other. */
internal fun chartSeries(reps: List<RepMetrics>): List<List<SeriesPoint>> {
    // Never before the rep's own movement is over: the next series starts half a second before its rep.
    val ends = reps.zipWithNext { rep, next ->
        maxOf(rep.concentricEndMs, rep.eccentricEndMs ?: 0L, next.series.firstOrNull()?.tMs ?: 0L)
    }
    return reps.mapIndexed { i, rep ->
        val from = ends.getOrNull(i - 1) ?: Long.MIN_VALUE
        val until = ends.getOrNull(i) ?: Long.MAX_VALUE
        rep.series.filter { it.tMs in from..<until }
    }
}

/** Y range covering [values] (and 0, so the baseline is always on the chart), padded 5%. */
internal fun chartValueRange(values: List<Double>): ClosedFloatingPointRange<Double> {
    val lo = minOf(0.0, values.minOrNull() ?: 0.0)
    val hi = maxOf(0.0, values.maxOrNull() ?: 0.0)
    val pad = (hi - lo).coerceAtLeast(1e-6) * 0.05
    return (lo - pad)..(hi + pad)
}

/**
 * Height (cm) on top, velocity (m/s) below — two charts, ONE time axis (never one chart with two
 * y-axes). Peak, sticking point and second peak are marked on both; a cursor follows playback.
 */
@Composable
fun HeightVelocityCharts(reps: List<RepMetrics>, currentMs: Long, estimated: Boolean = false, modifier: Modifier = Modifier) {
    val time = chartTimeRange(reps) ?: return
    val heights = chartValueRange(reps.flatMap { r -> r.series.map { it.heightM * 100 } })
    val velocities = chartValueRange(reps.flatMap { r -> r.series.map { it.velocityMs } })
    val line = LocalVideoAccent.current
    val axis = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    Column(modifier) {
        val est = if (estimated) " · est." else ""
        ChartTitle("HEIGHT (cm)$est", "${formatHeightCm(heights.start)} … ${formatHeightCm(heights.endInclusive)}")
        SeriesChart(reps, time, heights, currentMs, line, axis, value = { it.heightM * 100 })
        ChartTitle("VELOCITY (m/s)$est", "${formatSpeed(velocities.start)} … ${formatSpeed(velocities.endInclusive)}")
        SeriesChart(reps, time, velocities, currentMs, line, axis, value = { it.velocityMs })
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            AxisLabel("0 s", Modifier.weight(1f))
            AxisLabel("%.1f s".format((time.last - time.first) / 1000.0))
        }
        Row(Modifier.padding(top = 4.dp)) {
            Legend("● peak (approx.)", VideoColors.Gold)
            Legend("● sticking point", VideoColors.Red)
            Legend("● second peak", VideoColors.Orange)
        }
    }
}

@Composable
private fun SeriesChart(
    reps: List<RepMetrics>,
    time: LongRange,
    range: ClosedFloatingPointRange<Double>,
    currentMs: Long,
    lineColor: Color,
    axisColor: Color,
    value: (SeriesPoint) -> Double,
) {
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        fun x(tMs: Long) = ((tMs - time.first).toFloat() / (time.last - time.first)) * size.width
        fun y(v: Double) = (size.height * (1 - (v - range.start) / (range.endInclusive - range.start))).toFloat()
        drawLine(axisColor, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), strokeWidth = 1f)
        reps.zip(chartSeries(reps)).forEach { (rep, series) ->
            if (series.size < 2) return@forEach
            val path = Path()
            series.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.tMs), y(value(p))) else path.lineTo(x(p.tMs), y(value(p))) }
            drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx()))
            // Same colours as the legend below; each marker sits on its own series sample.
            drawMarker(markerSample(rep.peakVelocity, rep.series), VideoColors.Gold, ::x, ::y, value)
            rep.stickingPoint?.let { drawMarker(markerSample(it, rep.series), VideoColors.Red, ::x, ::y, value) }
            rep.secondPeak?.let { drawMarker(markerSample(it, rep.series), VideoColors.Orange, ::x, ::y, value) }
        }
        if (currentMs in time) drawLine(axisColor, Offset(x(currentMs), 0f), Offset(x(currentMs), size.height), strokeWidth = 2f)
    }
}

private fun DrawScope.drawMarker(
    point: SeriesPoint?,
    color: Color,
    x: (Long) -> Float,
    y: (Double) -> Float,
    value: (SeriesPoint) -> Double,
) {
    if (point == null) return
    drawLine(color.copy(alpha = 0.35f), Offset(x(point.tMs), 0f), Offset(x(point.tMs), size.height), strokeWidth = 1f)
    drawCircle(color, radius = 4.dp.toPx(), center = Offset(x(point.tMs), y(value(point))))
}

@Composable
private fun ChartTitle(title: String, range: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)) {
        Text(title, color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        AxisLabel(range)
    }
}

@Composable
private fun AxisLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 13.sp, modifier = modifier)
}

@Composable
private fun Legend(text: String, color: Color) {
    Text(text, color = color, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
}
