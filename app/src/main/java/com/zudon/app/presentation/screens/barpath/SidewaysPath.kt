package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MetricKind
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.tan

/** Where there is only room for one number: how wide the path is, from the furthest point on one side to the furthest on the other. */
internal const val SIDEWAYS_WIDTH = "Sideways, full width"

internal const val WRONG_SIDE_TEXT = "Wrong side? Then in and out are swapped."

/** How the lift is seen: what the two sides of the path are called, and whether the phone's lean is known. */
internal data class SidewaysView(
    /** Null = the lift doesn't use "You face": left and right of the picture. */
    val lifterFacesRight: Boolean?,
    val isLeanUnknown: Boolean,
)

internal val BarPathCaptureUiState.sidewaysView: SidewaysView
    get() = SidewaysView(lifterFacesRight.takeIf { isBarInFront }, isLeanUnknown)

/**
 * An imported video: nothing says how the phone was held. A saved result doesn't know where its video came from, but the
 * track of a recording has the lean.
 */
internal val BarPathCaptureUiState.isLeanUnknown: Boolean
    get() = (isImportedVideo || isReopened) && trackedSamples.isNotEmpty() && trackedSamples.first().phoneLean == null

/** The group "Sideways path" in Details. */
internal data class SidewaysPath(val rows: List<RepDetail>, val notes: List<String>)

internal fun sidewaysPath(analysis: BarPathAnalysis, view: SidewaysView): SidewaysPath {
    val leanNote = leanNote(analysis.rangeOfMotionCm).takeIf { view.isLeanUnknown }
    fun width(label: String) = RepDetail(label, "%.1f cm".format(analysis.barPathDeviationCm), MetricKind.HEIGHT)
    val metrics = analysis.metrics ?: return SidewaysPath(listOf(width("Full width")), listOfNotNull(leanNote))
    fun side(label: String, cm: Double) = RepDetail(label, if (cm < 0.5) "under 0.5 cm" else "%.1f cm".format(cm), MetricKind.HEIGHT)
    if (view.lifterFacesRight == null) {
        val (left, right) = leftAndRightCm(metrics)
        return SidewaysPath(
            listOf(side("To the left", left), side("To the right", right), width("Full width, left + right")),
            listOfNotNull("Left and right of the picture are the furthest points, measured from where the lift started.", leanNote)
        )
    }
    val (inCm, outCm) = inAndOutCm(metrics, view.lifterFacesRight)
    return SidewaysPath(
        listOf(side("In, to your body", inCm), side("Out, away from you", outCm), width("Full width, in + out")),
        listOfNotNull("In and out are the furthest points, measured from where the lift started.", leanNote)
    )
}

/** How far the bar went to each side of the place where the lift started. */
private fun leftAndRightCm(metrics: RepMetrics): Pair<Double, Double> =
    (-metrics.driftMinCm).coerceAtLeast(0.0) to metrics.driftMaxCm.coerceAtLeast(0.0)

/** The bar is in front of the lifter, so where they look is away from the body. */
internal fun inAndOutCm(metrics: RepMetrics, lifterFacesRight: Boolean): Pair<Double, Double> {
    val (left, right) = leftAndRightCm(metrics)
    return if (lifterFacesRight) left to right else right to left
}

/** The width of the path. The lift starts at 0, so it's always both sides together. */
internal fun fullWidthCm(metrics: RepMetrics): Double = metrics.driftMaxCm - metrics.driftMinCm

/** A phone that leans by 1 degree moves the top of the lift sideways by height × tan 1°. In steps of 0.5 cm. */
internal fun leanNote(liftHeightCm: Double): String {
    val halves = (liftHeightCm * tan(PI / 180) * 2).roundToInt().coerceAtLeast(1)
    val cm = if (halves % 2 == 0) "${halves / 2}" else String.format(Locale.US, "%.1f", halves / 2.0)
    return "Imported video: if the phone leaned to one side, this can be about $cm cm off per degree."
}

@Composable
internal fun SidewaysGroup(path: SidewaysPath, level: ConfidenceLevel, hasWeight: Boolean) = Column(Modifier.fillMaxWidth()) {
    val colors = LocalManga.current
    Text("Sideways path", style = ZudonType.Heading, color = colors.ink, modifier = Modifier.padding(top = 10.dp).semantics { heading() })
    path.rows.forEach { ConfidenceMetricRow(it.label, it.value, it.kind, level, hasWeight) }
    // Without numbers there is nothing to explain.
    if (level != ConfidenceLevel.RED) path.notes.forEach {
        Text(it, style = ZudonType.Small, color = colors.muted, modifier = Modifier.padding(bottom = 10.dp))
    }
}
