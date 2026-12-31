package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.VelocityAtHeight
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MetricKind
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.Slant
import com.zudon.app.util.PowerFormatter

/** One line of the list under the charts. */
internal data class RepDetail(val label: String, val value: String, val kind: MetricKind)

/** Everything about one rep that isn't in the tiles; [sideways] stands between the other lines. */
internal data class RepDetails(val before: List<RepDetail>, val sideways: SidewaysPath, val after: List<RepDetail>)

internal fun repDetails(analysis: BarPathAnalysis, view: SidewaysView): RepDetails {
    val metrics = analysis.metrics
    val zone = RepDetail("Zone", analysis.velocityZone.label, MetricKind.VELOCITY)
    val sideways = sidewaysPath(analysis, view)
    val peakPower = RepDetail("Peak power, about", PowerFormatter.formatBoth(analysis.peakPowerWatts), MetricKind.POWER)
    if (metrics == null) return RepDetails(listOf(zone), sideways, listOf(peakPower))
    val before = listOf(
        RepDetail("Lift time", "%.2f s".format((metrics.concentricEndMs - metrics.liftOffMs) / 1000.0), MetricKind.VELOCITY),
        zone,
        RepDetail("Lockout height", "%.1f cm".format(metrics.fullLockoutCm), MetricKind.HEIGHT),
        RepDetail("Peak speed, about", metrics.peakVelocity.describe(), MetricKind.VELOCITY),
        RepDetail("Sticking point", metrics.stickingPoint?.describe() ?: "none", MetricKind.VELOCITY),
        RepDetail("Second peak", metrics.secondPeak?.describe() ?: "none", MetricKind.VELOCITY),
    )
    val after = listOf(
        peakPower,
        RepDetail("Lowering", metrics.eccentricDurationMs?.let(::loweringTime) ?: "not in the clip", MetricKind.VELOCITY),
        RepDetail("Lowering, peak speed", metrics.peakEccentricVelocityMs?.let { "${formatSpeed(it)} m/s" } ?: "not in the clip", MetricKind.VELOCITY),
    )
    return RepDetails(before, sideways, after)
}

private fun VelocityAtHeight.describe() = "${formatSpeed(velocityMs)} m/s at ${formatHeightCm(heightCm)} cm"

@Composable
internal fun RepDetailsList(analysis: BarPathAnalysis, level: ConfidenceLevel, hasWeight: Boolean, view: SidewaysView) =
    MangaPanel("rep numbers", slant = Slant.LEFT) {
        val details = repDetails(analysis, view)
        details.before.forEach {
            ConfidenceMetricRow(it.label, it.value, it.kind, level, hasWeight)
            DetailLine()
        }
        SidewaysGroup(details.sideways, level, hasWeight)
        details.after.forEach {
            DetailLine()
            ConfidenceMetricRow(it.label, it.value, it.kind, level, hasWeight)
        }
    }

@Composable
private fun DetailLine() = Box(Modifier.fillMaxWidth().height(2.dp).background(LocalManga.current.ink))
