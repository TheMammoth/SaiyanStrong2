package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.VideoColors
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.util.MeasurementConfidenceCalculator
import com.saiyanstrong.domain.util.MetricDisplay
import com.saiyanstrong.domain.util.MetricKind
import com.saiyanstrong.domain.util.PlateTiltCalculator
import com.saiyanstrong.domain.util.metricDisplay
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray

internal fun ConfidenceLevel.color(): Color = when (this) {
    ConfidenceLevel.GREEN -> VideoColors.Gold
    ConfidenceLevel.AMBER -> VideoColors.Orange
    ConfidenceLevel.RED -> VideoColors.Red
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

/** Small coloured chip at the top of the result: ● Measured / ● Estimated / ● Path only. */
@Composable
fun ConfidenceChip(level: ConfidenceLevel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = level.color()
    Text(
        "● ${level.chipLabel()}  ⓘ", color = color, fontSize = 13.sp, fontWeight = FontWeight.Black,
        modifier = modifier
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}

/** Why the result got its level, and how to film so the next one is "Measured". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfidenceSheet(confidence: MeasurementConfidence, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SaiyanGray) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                "● ${confidence.level.chipLabel().uppercase()}", color = confidence.level.color(),
                fontSize = 16.sp, fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (confidence.level) {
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
                        "measure height or speed. Only the bar path is shown."
                },
                color = TextHigh, fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(Modifier.height(14.dp))
            SheetHeading("WHAT WE MEASURED (during the lift)")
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
            SheetRow(
                "Camera angle", confidence.tiltDeg?.let { "%.0f° off square".format(it) } ?: "square on, or not clear",
                "up to ${PlateTiltCalculator.ESTIMATED_ABOVE_DEG.toInt()}° = measured, more = estimated"
            )
            Spacer(Modifier.height(14.dp))
            SheetHeading("FILM BETTER NEXT TIME")
            listOf(
                "Fix the phone — a tripod, or leaned against something. Don't hold it.",
                "Film side-on, at right angles to the bar.",
                "Phone at hip height.",
                "Keep the whole plate in the picture for the whole set, with nothing in front of it.",
                "Record at 60 fps if your phone offers it.",
            ).forEach { tip ->
                Text("• $tip", color = TextHigh, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

/** Estimated only because of the camera angle: the phone itself stayed still. */
private fun onlyOffSquare(c: MeasurementConfidence): Boolean = MeasurementConfidenceCalculator.isOffSquare(c.tiltDeg) &&
    MeasurementConfidenceCalculator.level(c.camShiftPct, c.rejectedFrac, c.medianInliers) == ConfidenceLevel.GREEN

@Composable
private fun SheetHeading(text: String) {
    Text(
        text, color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun SheetRow(label: String, value: String, hint: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(value, color = TextHigh, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Text(hint, color = TextMuted, fontSize = 13.sp)
    }
}

/**
 * One metric row under the confidence rule: the value normally, with "est." on AMBER, or "—" with
 * the reason under the label when hidden.
 */
@Composable
fun ConfidenceMetricRow(
    label: String,
    value: String,
    kind: MetricKind,
    level: ConfidenceLevel,
    hasWeight: Boolean = true,
    valueColor: Color = NeonGreen,
    labelColor: Color = TextMuted,
    verticalPadding: Int = 6,
) {
    val display = metricDisplay(kind, level, hasWeight)
    Row(Modifier.fillMaxWidth().padding(vertical = verticalPadding.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, color = labelColor, fontSize = 13.sp)
            if (display is MetricDisplay.Hidden) {
                Text(display.reason, color = DangerRed.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
        Text(
            confidenceValue(display, value),
            color = if (display is MetricDisplay.Hidden) TextMuted else valueColor,
            fontSize = 14.sp, fontWeight = FontWeight.Black
        )
        if (display is MetricDisplay.Shown && display.estimated) {
            Text(" est.", color = VideoColors.Orange, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
