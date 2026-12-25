package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.model.VelocityAtHeight
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MetricKind
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.Slant
import com.saiyanstrong.util.PowerFormatter

/** One line of the list under the charts. */
internal data class RepDetail(val label: String, val value: String, val kind: MetricKind)

/** Everything about one rep that isn't in the tiles. */
internal fun repDetails(analysis: BarPathAnalysis, lifterFacesRight: Boolean): List<RepDetail> {
    val metrics = analysis.metrics
    val zone = RepDetail("Zone", analysis.velocityZone.label, MetricKind.VELOCITY)
    val deviation = RepDetail("Bar path deviation", "%.1f cm".format(analysis.barPathDeviationCm), MetricKind.HEIGHT)
    val peakPower = RepDetail("Peak power, about", PowerFormatter.formatBoth(analysis.peakPowerWatts), MetricKind.POWER)
    if (metrics == null) return listOf(zone, deviation, peakPower)
    val (toBodyCm, awayCm) = driftCm(metrics, lifterFacesRight)
    return listOf(
        RepDetail("Lift time", "%.2f s".format((metrics.concentricEndMs - metrics.liftOffMs) / 1000.0), MetricKind.VELOCITY),
        zone,
        RepDetail("Lockout height", "%.1f cm".format(metrics.fullLockoutCm), MetricKind.HEIGHT),
        RepDetail("Peak speed, about", metrics.peakVelocity.describe(), MetricKind.VELOCITY),
        RepDetail("Sticking point", metrics.stickingPoint?.describe() ?: "none", MetricKind.VELOCITY),
        RepDetail("Second peak", metrics.secondPeak?.describe() ?: "none", MetricKind.VELOCITY),
        RepDetail("Drift, to the body", driftText(toBodyCm), MetricKind.HEIGHT),
        RepDetail("Drift, away", driftText(awayCm), MetricKind.HEIGHT),
        deviation,
        peakPower,
        RepDetail("Lowering", metrics.eccentricDurationMs?.let(::loweringTime) ?: "not in the clip", MetricKind.VELOCITY),
        RepDetail("Lowering, peak speed", metrics.peakEccentricVelocityMs?.let { "${formatSpeed(it)} m/s" } ?: "not in the clip", MetricKind.VELOCITY),
    )
}

private fun VelocityAtHeight.describe() = "${formatSpeed(velocityMs)} m/s at ${formatHeightCm(heightCm)} cm"

/** How far the bar went to the body and away from it during the lift. It's in front of the lifter, so where they look is away. */
internal fun driftCm(metrics: RepMetrics, lifterFacesRight: Boolean): Pair<Double, Double> {
    val left = (-metrics.driftMinCm).coerceAtLeast(0.0)
    val right = metrics.driftMaxCm.coerceAtLeast(0.0)
    return if (lifterFacesRight) left to right else right to left
}

private fun driftText(cm: Double): String = if (cm < 0.5) "under 0.5 cm" else "%.1f cm".format(cm)

@Composable
internal fun RepDetailsList(analysis: BarPathAnalysis, level: ConfidenceLevel, hasWeight: Boolean, lifterFacesRight: Boolean) =
    MangaPanel("rep numbers", slant = Slant.LEFT) {
        repDetails(analysis, lifterFacesRight).forEachIndexed { i, detail ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(2.dp).background(LocalManga.current.ink))
            ConfidenceMetricRow(detail.label, detail.value, detail.kind, level, hasWeight)
        }
    }
