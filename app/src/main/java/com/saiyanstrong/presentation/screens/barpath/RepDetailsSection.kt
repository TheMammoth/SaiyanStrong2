package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.VelocityAtHeight
import com.saiyanstrong.domain.model.driftDirection
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import kotlin.math.abs

/** Detailed metrics of one rep (from the offline video pipeline) + the lifter-facing toggle that
 * turns horizontal drift into "towards / away from the body". */
@Composable
fun RepDetailsSection(
    title: String,
    metrics: RepMetrics,
    lifterFacesRight: Boolean,
    onToggleFacing: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, color = PowerAmber, fontSize = 11.sp, fontWeight = FontWeight.Black,
            letterSpacing = 1.sp, modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onToggleFacing) {
            Text(
                "LIFTER FACES ${if (lifterFacesRight) "RIGHT →" else "← LEFT"}",
                color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Black
            )
        }
    }
    DetailRow("Concentric time", "%.2f s".format((metrics.concentricEndMs - metrics.liftOffMs) / 1000.0))
    DetailRow("Lockout height", "%.1f cm".format(metrics.fullLockoutCm))
    DetailRow("Peak velocity", metrics.peakVelocity.describe())
    DetailRow("Sticking point", metrics.stickingPoint?.describe() ?: "no sticking point")
    DetailRow("Second peak", metrics.secondPeak?.describe() ?: "—")
    DetailRow("Drift", driftText(metrics, lifterFacesRight))
    DetailRow(
        "Lowering",
        if (metrics.eccentricDurationMs != null && metrics.peakEccentricVelocityMs != null) {
            "%.2f s · peak %s m/s".format(metrics.eccentricDurationMs / 1000.0, formatSpeed(metrics.peakEccentricVelocityMs))
        } else "not in the clip"
    )
}

private fun VelocityAtHeight.describe() = "%s m/s at %.0f cm".format(formatSpeed(velocityMs), heightCm)

/** Both horizontal extremes during the lift, each as "X cm towards/away from the body". */
private fun driftText(m: RepMetrics, facesRight: Boolean): String {
    val parts = listOf(m.driftMinCm, m.driftMaxCm)
        .filter { abs(it) >= 0.5 }
        .map { "%.1f cm %s".format(abs(it), driftDirection(it, facesRight)) }
    return parts.joinToString(" · ").ifEmpty { "under 0.5 cm — straight" }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
