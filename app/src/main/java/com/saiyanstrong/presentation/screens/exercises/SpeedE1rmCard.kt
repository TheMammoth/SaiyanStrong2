package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.util.LoadVelocityPoint
import com.saiyanstrong.domain.util.LoadVelocityProfile
import com.saiyanstrong.domain.util.ProfileResult
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextMuted
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Speed-based e1RM: the load-velocity profile (points + line), R², e1RM ± 1 SE and the singles log. */
@Composable
internal fun SpeedE1rmCard(ui: SpeedE1rmUi) {
    val data = ui.data
    val muted = TextMuted
    Column(
        Modifier.fillMaxWidth()
            .background(Armor, ArmorShapeSmall)
            .border(1.dp, Hairline, ArmorShapeSmall)
            .padding(12.dp)
    ) {
        Text(
            "SPEED-BASED e1RM", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold
        )
        val result = data.result
        val singles = ui.singlesMaxKg?.let { " (singles log: ${kg(it)})" } ?: ""
        when (result) {
            ProfileResult.NeedsMoreLoads ->
                Text("Analyse sets at ${LoadVelocityProfile.MIN_LOADS} different weights, each at least 10% heavier than the last, to unlock this.", color = TextHigh, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            is ProfileResult.NoSlope ->
                Text("Your heavier sets weren't slower, so no estimate yet — analyse a few more sets.", color = TextHigh, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            is ProfileResult.Estimate -> {
                val low = result.e1rmKg - result.standardErrorKg
                val high = result.e1rmKg + result.standardErrorKg
                Text(
                    "Speed-based e1RM: ${kg(result.e1rmKg)}$singles", color = NeonGreen, fontSize = 16.sp,
                    fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 6.dp)
                )
                Text("Range ${kg(low)} – ${kg(high)} (±1 standard error)", color = TextHigh, fontSize = 13.sp)
                Text("Rough estimate · R² %.2f".format(result.fit.r2), color = PowerAmber, fontSize = 13.sp)
                if (result.rough) {
                    Text("Your sets don't line up well, so trust this even less.", color = PowerAmber, fontSize = 13.sp)
                }
                Text(
                    "Studies find this off by 10–15% for one person. Your logged singles are the real number.",
                    color = muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        ui.note?.let { Text(it, style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 4.dp)) }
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
            color = muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)
        )
        Text("A second opinion — it doesn't change your max.", color = muted, fontSize = 13.sp)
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
        drawLine(colors.ink.copy(alpha = 0.3f), Offset(0f, size.height), Offset(size.width, size.height))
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
