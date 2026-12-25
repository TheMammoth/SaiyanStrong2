package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.TextHigh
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
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MetricKind
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import kotlin.math.abs

/** Detailed metrics of one rep (from the offline video pipeline) + the lifter-facing toggle that
 * turns horizontal drift into "towards / away from the body". */
@Composable
fun RepDetailsSection(
    title: String,
    metrics: RepMetrics,
    level: ConfidenceLevel,
    lifterFacesRight: Boolean,
    onToggleFacing: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onToggleFacing) {
            Text(
                "LIFTER FACES ${if (lifterFacesRight) "RIGHT →" else "← LEFT"}",
                color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black
            )
        }
    }
    DetailRow("Concentric time", "%.2f s".format((metrics.concentricEndMs - metrics.liftOffMs) / 1000.0), MetricKind.VELOCITY, level)
    DetailRow("Lockout height", "%.1f cm".format(metrics.fullLockoutCm), MetricKind.HEIGHT, level)
    DetailRow("Peak velocity (approx.)", metrics.peakVelocity.describe(), MetricKind.VELOCITY, level)
    DetailRow("Sticking point", metrics.stickingPoint?.describe() ?: "no sticking point", MetricKind.VELOCITY, level)
    DetailRow("Second peak", metrics.secondPeak?.describe() ?: "—", MetricKind.VELOCITY, level)
    DetailRow("Drift", driftText(metrics, lifterFacesRight), MetricKind.HEIGHT, level)
    DetailRow(
        "Lowering",
        if (metrics.eccentricDurationMs != null && metrics.peakEccentricVelocityMs != null) {
            "%.2f s · peak %s m/s".format(metrics.eccentricDurationMs / 1000.0, formatSpeed(metrics.peakEccentricVelocityMs))
        } else "not in the clip",
        MetricKind.VELOCITY, level
    )
    Text(
        "Mean speed = lift height ÷ time from lift-off (bar faster than 0.05 m/s) to the end of the lift.",
        color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)
    )
}

private fun VelocityAtHeight.describe() = "${formatSpeed(velocityMs)} m/s at ${formatHeightCm(heightCm)} cm"

/** Both horizontal extremes during the lift, each as "X cm towards/away from the body". */
private fun driftText(m: RepMetrics, facesRight: Boolean): String {
    val parts = listOf(m.driftMinCm, m.driftMaxCm)
        .filter { abs(it) >= 0.5 }
        .map { "%.1f cm %s".format(abs(it), driftDirection(it, facesRight)) }
    return parts.joinToString(" · ").ifEmpty { "under 0.5 cm — straight" }
}

@Composable
private fun DetailRow(label: String, value: String, kind: MetricKind, level: ConfidenceLevel) {
    ConfidenceMetricRow(
        label, value, kind, level, valueColor = TextHigh, labelColor = TextMuted, verticalPadding = 3
    )
}
