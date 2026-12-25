package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.util.LoadVelocityPoint
import com.saiyanstrong.domain.util.LoadVelocityProfile
import com.saiyanstrong.domain.util.ProfileResult
import com.saiyanstrong.presentation.theme.SaiyanType
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Speed-based e1RM: the load-velocity profile (points + line), R², e1RM ± 1 SE and the singles log. */
@Composable
internal fun SpeedE1rmCard(ui: SpeedE1rmUi) {
    val data = ui.data
    val colors = LocalManga.current
    MangaPanel("speed based 1RM") {
        Text("Speed-based 1RM", style = SaiyanType.Title, color = colors.ink)
        val result = data.result
        when (result) {
            ProfileResult.NeedsMoreLoads -> Text(
                "Analyse sets at ${LoadVelocityProfile.MIN_LOADS} different weights, each at least 10% heavier than the last, to unlock this.",
                style = SaiyanType.Body, color = colors.ink, modifier = Modifier.padding(top = 6.dp)
            )
            is ProfileResult.NoSlope -> Text(
                "Your heavier sets weren't slower, so no estimate yet. Analyse a few more sets.",
                style = SaiyanType.Body, color = colors.ink, modifier = Modifier.padding(top = 6.dp)
            )
            is ProfileResult.Estimate -> {
                val low = result.e1rmKg - result.standardErrorKg
                val high = result.e1rmKg + result.standardErrorKg
                FitText(kg(result.e1rmKg), SaiyanType.Display, colors.ink)
                ui.singlesMaxKg?.let { Text("Singles log: ${kg(it)}", style = SaiyanType.Body, color = colors.ink) }
                Text("Range ${kg(low)} – ${kg(high)} (±1 standard error)", style = SaiyanType.Body, color = colors.ink)
                Text("Rough estimate · R² %.2f".format(result.fit.r2), style = SaiyanType.Body, color = colors.ink)
                if (result.rough) Text("Your sets don't line up well, so trust this even less.", style = SaiyanType.Body, color = colors.ink)
                Text(
                    "Studies find this off by 10–15% for one person. Your logged singles are the real number.",
                    style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        ui.note?.let { Text(it, style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(top = 4.dp)) }
        if (data.points.isNotEmpty()) {
            ProfileChart(data.points, result, data.mvtMs, Modifier.fillMaxWidth().height(150.dp).padding(top = 10.dp))
        }
        val mvtSource = when {
            data.learnedFromSingles > 0 -> "learned from ${data.learnedFromSingles} RPE 10 single" + if (data.learnedFromSingles > 1) "s" else ""
            data.learnWanted -> "no RPE 10 singles analysed yet, using the setting"
            else -> "change it in Settings"
        }
        Text(
            "MVT %.2f m/s (%s) · %d sets, last 90 days".format(data.mvtMs, mvtSource, data.points.size),
            style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(top = 6.dp)
        )
        Text("A second opinion. It doesn't change your max.", style = SaiyanType.Small, color = colors.muted)
    }
}

private fun kg(value: Double) = "${value.roundToInt()} kg"

/** Velocity (y) against load (x): the sets as dots, the fitted line and a dashed MVT line. */
@Composable
private fun ProfileChart(points: List<LoadVelocityPoint>, result: ProfileResult, mvtMs: Double, modifier: Modifier) {
    val estimate = result as? ProfileResult.Estimate
    val fit = estimate?.fit ?: (result as? ProfileResult.NoSlope)?.fit
    val colors = LocalManga.current
    Canvas(modifier) {
        val minX = points.minOf { it.loadKg } * 0.9
        val maxX = max(points.maxOf { it.loadKg }, estimate?.e1rmKg ?: 0.0) * 1.05
        val maxY = max(points.maxOf { it.velocityMs }, mvtMs) * 1.15
        val minY = 0.0
        fun pt(x: Double, y: Double) = Offset(
            ((x - minX) / (maxX - minX)).toFloat() * size.width,
            size.height - ((y - minY) / (maxY - minY)).toFloat().coerceIn(0f, 1f) * size.height
        )
        drawLine(colors.muted, Offset(0f, size.height), Offset(size.width, size.height))
        drawLine(
            colors.muted, pt(minX, mvtMs), pt(maxX, mvtMs), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
        )
        fit?.let { f ->
            val x1 = minX
            val x2 = estimate?.e1rmKg?.let { min(it, maxX) } ?: maxX
            drawLine(colors.ink, pt(x1, f.intercept + f.slope * x1), pt(x2, f.intercept + f.slope * x2), strokeWidth = 2.dp.toPx())
        }
        points.forEach { drawCircle(colors.ink, radius = 4.dp.toPx(), center = pt(it.loadKg, it.velocityMs)) }
        estimate?.let { drawCircle(colors.redText, radius = 5.dp.toPx(), center = pt(it.e1rmKg, mvtMs)) }
    }
}
