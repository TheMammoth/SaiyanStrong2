package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MeasurementConfidence
import com.zudon.app.domain.util.MeasurementConfidenceCalculator
import com.zudon.app.domain.util.MetricDisplay
import com.zudon.app.domain.util.MetricKind
import com.zudon.app.domain.util.PlateTiltCalculator
import com.zudon.app.domain.util.metricDisplay
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** In front of the word, so the level isn't only a colour. */
private fun ConfidenceLevel.symbol(): String = when (this) {
    ConfidenceLevel.GREEN -> "✓"
    ConfidenceLevel.AMBER -> "~"
    ConfidenceLevel.RED -> "✕"
}

internal fun ConfidenceLevel.chipLabel(): String = when (this) {
    ConfidenceLevel.GREEN -> "Measured"
    ConfidenceLevel.AMBER -> "Estimated"
    ConfidenceLevel.RED -> "Path only"
}

/** The value text for a metric under the confidence rule: "—" when hidden. */
internal fun confidenceValue(display: MetricDisplay, value: String): String = when (display) {
    is MetricDisplay.Hidden -> "—"
    is MetricDisplay.Shown -> value
}

/** "✓ Measured", "~ Estimated" or "✕ Path only"; a tap explains it. */
@Composable
internal fun ConfidenceChip(level: ConfidenceLevel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Row(
        modifier.heightIn(min = 48.dp).cutBox("confidence", colors.panel, colors.ink, ink = BoxInk.CLEAN)
            .clickable(role = Role.Button, onClickLabel = "Why", onClick = onClick).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Text(level.symbol(), style = ZudonType.Heading, color = colors.ink)
        Text(level.chipLabel(), style = ZudonType.Heading, color = colors.ink)
    }
}

/** Why the result got its level, and how to film so the next one is "Measured". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfidenceSheet(confidence: MeasurementConfidence, onDismiss: () -> Unit) {
    MangaSheet("confidence", onDismiss) {
        val ink = LocalManga.current.ink
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("${confidence.level.symbol()} ${confidence.level.chipLabel()}", style = ZudonType.Title, color = ink)
            Spacer(Modifier.height(8.dp))
            Text(
                when (confidence.level.takeIf { !confidence.armIsRuler || it == ConfidenceLevel.RED }) {
                    null -> BodyWords.ARM_RULER
                    ConfidenceLevel.GREEN -> "The phone stayed still and the plate was tracked in every frame of the " +
                        "lift. All numbers are measured."
                    ConfidenceLevel.AMBER -> if (confidence.plateUnsure) "The app wasn't sure about the plate, and the plate " +
                        "sets the scale. Check that the line is on the biggest plate: More, then Fix plate size."
                    else if (confidence.romFarOff) "The range of motion is far from what's usual for " +
                        "this lift. Check that the line is on the biggest plate: More, then Fix plate size."
                    else if (confidence.waysDiffer) "The app follows the plate in two ways, and they didn't agree in " +
                        "part of the lift. Something may have been in front of the plate."
                    else if (onlyOffSquare(confidence)) "The phone was turned or tilted away from the " +
                        "plate. The app corrected for it, so the numbers are good estimates — compare them with care."
                    else "The phone moved a little or a few frames couldn't be used. The app " +
                        "corrected for it, so the numbers are good estimates — compare them with care."
                    ConfidenceLevel.RED -> "The phone moved too much, or too many frames couldn't be used, to " +
                        "measure height or speed. Only the ${if (confidence.armIsRuler) "path" else "bar path"} is shown."
                },
                style = ZudonType.Body, color = ink
            )
            Spacer(Modifier.height(14.dp))
            SheetHeading("What we measured during the lift")
            SheetRow(
                "Phone moved", "%.1f%% of the frame".format(confidence.camShiftPct),
                "under ${MeasurementConfidenceCalculator.GREEN_MAX_SHIFT_PCT.toInt()}% = measured, " +
                    "under ${MeasurementConfidenceCalculator.AMBER_MAX_SHIFT_PCT.toInt()}% = estimated"
            )
            SheetRow(
                "Frames that couldn't be used", "%.0f%%".format(confidence.rejectedFrac * 100),
                "0% = measured, under ${(MeasurementConfidenceCalculator.AMBER_MAX_REJECTED * 100).toInt()}% = estimated"
            )
            SheetRow(
                "Background points matched", "${confidence.medianInliers} per frame",
                "${MeasurementConfidenceCalculator.AMBER_MIN_INLIERS} or more needed to correct for the phone moving"
            )
            if (!confidence.armIsRuler) SheetRow(
                "Camera angle", confidence.tiltDeg?.let { "%.0f° off square".format(it) } ?: "square on, or not clear",
                "up to ${PlateTiltCalculator.ESTIMATED_ABOVE_DEG.toInt()}° = measured, more = estimated"
            )
            Spacer(Modifier.height(14.dp))
            SheetHeading("Film better next time")
            (listOf("Fix the phone — a tripod, or leaned against something. Don't hold it.") + (
                if (confidence.armIsRuler) listOf(
                    "Dips exactly from the side, pull-ups and chin-ups from straight behind.",
                    "Phone at the height of your belt, 3 m away.",
                    "Keep your belt in the picture for the whole set, with nothing in front of it.",
                    BELT_TIP, BodyWords.TAPS_TIP
                ) else listOf(
                    SIDE_TIP, "Phone at hip height.", "Keep the whole plate in the picture for the whole set, with nothing in front of it."
                )
            ) + "Record at 60 fps if your phone offers it.").forEach { tip ->
                Text("• $tip", style = ZudonType.Body, color = ink, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

/** Estimated only because of the camera angle: the phone itself stayed still. */
private fun onlyOffSquare(c: MeasurementConfidence): Boolean = MeasurementConfidenceCalculator.isOffSquare(c.tiltDeg) &&
    MeasurementConfidenceCalculator.level(c.camShiftPct, c.rejectedFrac, c.medianInliers) == ConfidenceLevel.GREEN

@Composable
private fun SheetHeading(text: String) =
    Text(text, style = ZudonType.Heading, color = LocalManga.current.ink, modifier = Modifier.padding(bottom = 6.dp))

@Composable
private fun SheetRow(label: String, value: String, hint: String) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        LabelAndValue(label, value)
        Text(hint, style = ZudonType.Small, color = colors.muted)
    }
}

/** Next to each other; with big text under each other. */
@Composable
private fun LabelAndValue(label: String, value: String) {
    val colors = LocalManga.current
    if (isBigText()) Column(Modifier.fillMaxWidth()) {
        Text(label, style = ZudonType.Body, color = colors.ink)
        Text(value, style = ZudonType.Heading, color = colors.ink)
    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = ZudonType.Body, color = colors.ink, modifier = Modifier.weight(1f))
        Text(value, style = ZudonType.Heading, color = colors.ink)
    }
}

/** One number under the confidence rule: the value, with "est." when it's estimated, or "—" with the reason when it's hidden. */
@Composable
internal fun ConfidenceMetricRow(
    label: String, value: String, kind: MetricKind, level: ConfidenceLevel, hasWeight: Boolean = true, modifier: Modifier = Modifier
) {
    val display = metricDisplay(kind, level, hasWeight)
    // "none" and "not in the clip" aren't estimates.
    val isEstimated = display is MetricDisplay.Shown && display.estimated && value.any(Char::isDigit)
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp)) {
        LabelAndValue(label, confidenceValue(display, value) + if (isEstimated) " est." else "")
        if (display is MetricDisplay.Hidden) Text(display.reason, style = ZudonType.Small, color = LocalManga.current.muted)
    }
}
