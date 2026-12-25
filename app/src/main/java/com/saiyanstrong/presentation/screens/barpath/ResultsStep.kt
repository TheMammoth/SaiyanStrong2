package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.VideoColors
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.util.MetricKind
import com.saiyanstrong.domain.util.REASON_PHONE_MOVED
import com.saiyanstrong.presentation.components.PrBadge
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.PowerFormatter
import com.saiyanstrong.util.barpath.scaleLabel

@Composable
internal fun ResultsStep(
    analysis: BarPathAnalysis?,
    repResults: List<RepResult> = emptyList(),
    confidence: MeasurementConfidence? = null,
    hasWeight: Boolean = true,
    scaleLabel: String? = null,
    calibrationFrame: Bitmap? = null,
    trackedSamples: List<BarPathSample> = emptyList(),
    canReplay: Boolean = false,
    onReplay: () -> Unit = {},
    canShare: Boolean = false,
    onShareRep: () -> Unit = {},
    lifterFacesRight: Boolean = true,
    onToggleFacing: () -> Unit = {},
    videoPath: String? = null,
    videoWidthPx: Int = 0,
    videoHeightPx: Int = 0,
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    coachSummaries: Map<Int, String> = emptyMap(),
    onCoachSummaryNeeded: (Int) -> Unit = {},
    isCoach: Boolean = false,
    coachSummaryLoading: Boolean = false,
    onExportCsv: () -> Unit = {},
    timeOffsetMs: Long = 0L,
    prLabel: String? = null,
    isReopened: Boolean = false,
    isSaving: Boolean = false,
    repMismatch: Pair<Int, Int>? = null,
    onAcceptRepUpdate: () -> Unit = {},
    onDismissRepMismatch: () -> Unit = {},
    onSave: () -> Unit,
    velocityLoss: Double? = null,
    velocityLossTargetPct: Int = 20,
    onChangeVelocityLossTarget: (Int) -> Unit = {},
    /** Set when shown in the video-first screen's DETAILS sheet: charts follow this playback, the
     * player / share / save live on the video screen instead. */
    playback: ResultPlayback? = null,
    /** Sheet only — tapping a rep plays just that rep on the video. */
    onPlayRep: (LongRange) -> Unit = {},
    pathColorBySpeed: Boolean = true,
    onTogglePathColor: () -> Unit = {},
    /** Sheet only: the set label in full and the change since last time. */
    resultLabel: String? = null,
    changeVsLastTime: String? = null,
) {
    if (analysis == null) return
    if (playback == null) RepMismatchDialog(repMismatch, onAcceptRepUpdate, onDismissRepMismatch)
    val isSet = repResults.size >= 2
    // Which rep's details are shown: the best rep until the user taps another one.
    var selectedIndex by remember(repResults) { mutableStateOf<Int?>(null) }
    val selected = repResults.firstOrNull { it.index == selectedIndex }
    // The rep whose details are on screen (best rep until another is tapped) — its Coach summary.
    val shownRep = selected ?: repResults.maxByOrNull { it.analysis.meanConcentricVelocityMs }
    val level = confidence?.level ?: ConfidenceLevel.GREEN
    var showConfidenceSheet by remember { mutableStateOf(false) }
    if (showConfidenceSheet && confidence != null) {
        ConfidenceSheet(confidence, onDismiss = { showConfidenceSheet = false })
    }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        if (playback != null) {
            resultLabel?.let {
                Text(it, color = TextHigh, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            }
            changeVsLastTime?.takeIf { level != ConfidenceLevel.RED }?.let {
                Text(it, color = TextHigh, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            if (confidence != null) ConfidenceChip(level, onClick = { showConfidenceSheet = true })
            if (prLabel != null) {
                Spacer(Modifier.width(8.dp))
                PrBadge(prLabel)
            }
        }
        scaleLabel?.let {
            Text(
                "Scale: $it", color = TextMuted, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        confidence?.tiltDeg?.let {
            Text(tiltLabel(it), color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
        }
        confidence?.phoneLean?.description()?.let {
            Text("$it · corrected", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
        }
        val repMetrics = repResults.mapNotNull { it.analysis.metrics }
        if (playback != null && repMetrics.isNotEmpty()) {
            ResultCharts(repMetrics, playback.positionMs, level, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        } else if (calibrationFrame != null && trackedSamples.size >= 2) {
            Text(
                "TRACKED PATH — should follow the bar in a clean line", color = PowerAmber, fontSize = 13.sp,
                fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 6.dp)
            )
            TrackedPathPreview(
                frame = calibrationFrame,
                samples = trackedSamples,
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
            )
            Spacer(Modifier.height(16.dp))
        }
        // Coach tier only, under the charts. Hidden unless a summary actually arrived.
        val coachSummary = shownRep?.let { coachSummaries[it.index] }
        if (shownRep != null && coachSummary != null) {
            CoachSummaryCard(
                title = if (isSet) "COACH SUMMARY — REP ${shownRep.index}" else "COACH SUMMARY",
                summary = coachSummary
            )
            Spacer(Modifier.height(16.dp))
        } else if (shownRep != null && isCoach && level != ConfidenceLevel.RED) {
            // Nothing is sent until the user asks: the rep's numbers (no video) go to the summary function.
            OutlinedButton(onClick = { onCoachSummaryNeeded(shownRep.index) }, enabled = !coachSummaryLoading, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (coachSummaryLoading) "GETTING COACH SUMMARY…" else if (isSet) "GET COACH SUMMARY — REP ${shownRep.index}" else "GET COACH SUMMARY",
                    color = PowerAmber, fontWeight = FontWeight.Black
                )
            }
            Text("Sends this rep's numbers (no video) to make the summary.", color = TextMuted, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
        }
        if (isSet) {
            SetResultsSection(repResults, selectedIndex = selected?.index, level = level, velocityLoss = velocityLoss, onSelect = { index ->
                selectedIndex = index
                if (playback != null) repResults.firstOrNull { it.index == index }?.analysis?.metrics?.let { onPlayRep(repPlayRange(it)) }
            })
            if (velocityLoss != null && level != ConfidenceLevel.RED) {
                Text(
                    "Speed loss within a set is the most reliable number: same video, same scale.",
                    color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Best rep", color = PowerAmber, fontSize = 13.sp,
                fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        HorsepowerBox(analysis.meanPowerWatts, level, hasWeight, isSet, Modifier.padding(top = 4.dp, bottom = 8.dp))
        ConfidenceMetricRow("Peak velocity (approx.)", "${formatSpeed(analysis.peakVelocityMs)} m/s", MetricKind.VELOCITY, level)
        ConfidenceMetricRow(
            "Mean concentric velocity", "${formatSpeed(analysis.meanConcentricVelocityMs)} m/s", MetricKind.VELOCITY, level
        )
        ConfidenceMetricRow("Zone", analysis.velocityZone.label, MetricKind.VELOCITY, level)
        ConfidenceMetricRow("Peak power (approx.)", PowerFormatter.formatBoth(analysis.peakPowerWatts), MetricKind.POWER, level, hasWeight)
        ConfidenceMetricRow("Range of motion", "%.1f cm".format(analysis.rangeOfMotionCm), MetricKind.HEIGHT, level)
        ConfidenceMetricRow("Bar path deviation", "%.1f cm".format(analysis.barPathDeviationCm), MetricKind.HEIGHT, level)
        (selected?.analysis ?: analysis).metrics?.let { metrics ->
            RepDetailsSection(
                title = selected?.let { "REP ${it.index} DETAILS" } ?: if (isSet) "BEST REP DETAILS" else "REP DETAILS",
                metrics = metrics, level = level, lifterFacesRight = lifterFacesRight, onToggleFacing = onToggleFacing
            )
        }

        if (playback != null && isSet) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Target speed loss (this lift)", color = TextHigh, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { onChangeVelocityLossTarget(-5) }) { Text("−", color = NeonGreen, fontWeight = FontWeight.Black) }
                Text("$velocityLossTargetPct%", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
                TextButton(onClick = { onChangeVelocityLossTarget(5) }) { Text("+", color = NeonGreen, fontWeight = FontWeight.Black) }
            }
        }
        if (playback != null) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onTogglePathColor).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Path colour", color = TextHigh, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(
                    if (pathColorBySpeed) "SPEED" else "SINGLE COLOUR", color = NeonGreen, fontSize = 13.sp,
                    fontWeight = FontWeight.Black
                )
            }
            if (pathColorBySpeed && level != ConfidenceLevel.RED && repMetrics.isNotEmpty()) {
                SpeedLegend(repMetrics.maxOf { it.peakVelocity.velocityMs })
            }
        }
        Spacer(Modifier.height(20.dp))
        if (canReplay) {
            OutlinedButton(onClick = onReplay, modifier = Modifier.fillMaxWidth()) {
                Text("▶ Replay with bar path", fontWeight = FontWeight.Black, color = NeonGreen)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (canShare && playback == null) {
            OutlinedButton(onClick = onShareRep, modifier = Modifier.fillMaxWidth()) {
                Text("Share rep card", fontWeight = FontWeight.Black, color = PowerAmber)
            }
            Spacer(Modifier.height(8.dp))
        }
        // Debug builds only: every tracked frame as CSV (positions, confidence, homography, height, speed).
        if (BuildConfig.DEBUG && trackedSamples.isNotEmpty()) {
            TextButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) {
                Text("Export CSV (debug)", fontSize = 13.sp, color = TextMuted)
            }
        }
        if (!isReopened && playback == null) {
            SaiyanButton(onClick = onSave, enabled = !isSaving, modifier = Modifier.fillMaxWidth()) {
                Text(if (isSaving) "SAVING…" else "SAVE TO SET  >>>", fontWeight = FontWeight.Black)
            }
        }
    }
}

/** "The video shows N reps, the set says M. Update the set?" */
@Composable
internal fun RepMismatchDialog(repMismatch: Pair<Int, Int>?, onAccept: () -> Unit, onDismiss: () -> Unit) {
    val (videoReps, setReps) = repMismatch ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SaiyanGray,
        title = { Text("Rep count", color = PowerAmber, fontWeight = FontWeight.Black) },
        text = {
            Text(
                "The video shows $videoReps ${if (videoReps == 1) "rep" else "reps"}, the set says $setReps. Update the set?",
                color = TextHigh
            )
        },
        confirmButton = { TextButton(onClick = onAccept) { Text("Update", color = NeonGreen, fontWeight = FontWeight.Black) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep $setReps", color = TextMuted) } }
    )
}

/** A Coach-tier coaching read-out for one rep (from the vbt-summary function, cached in Room). */
@Composable
private fun CoachSummaryCard(title: String, summary: String) {
    Column(
        Modifier.fillMaxWidth()
            .background(Armor, ArmorShapeSmall)
            .border(1.dp, PowerAmber.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(12.dp)
    ) {
        Text(title, color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(6.dp))
        Text(summary, color = TextHigh, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** Per-rep list + a velocity-drop chart for a multi-rep set — the set's velocity curve is the core
 * VBT signal (velocity falling across reps = fatigue). */
@Composable
private fun SetResultsSection(reps: List<RepResult>, selectedIndex: Int?, level: ConfidenceLevel, velocityLoss: Double?, onSelect: (Int) -> Unit) {
    val hidden = level == ConfidenceLevel.RED
    // The header adds its own " · est." on AMBER, so ask for the plain label.
    val lossText = speedLossLabel(velocityLoss, if (hidden) ConfidenceLevel.RED else ConfidenceLevel.GREEN)
    Text(
        "SET — ${reps.size} REPS" + (lossText?.let { " · $it" } ?: "") + if (level == ConfidenceLevel.AMBER) " · est." else "", color = NeonGreen, fontSize = 13.sp,
        fontWeight = FontWeight.Black
    )
    Spacer(Modifier.height(8.dp))
    if (hidden) {
        Text(REASON_PHONE_MOVED, color = DangerRed.copy(alpha = 0.85f), fontSize = 13.sp)
    } else {
        VelocityDropChart(
            reps.map { it.analysis.meanConcentricVelocityMs.toFloat() },
            modifier = Modifier.fillMaxWidth().height(120.dp)
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        listOf("Rep" to 0.8f, "Average" to 1.1f, "Peak" to 0.9f, "ROM" to 0.8f, "Down" to 0.7f).forEach { (title, weight) ->
            Text(title, color = TextMuted, fontSize = 14.sp, modifier = Modifier.weight(weight))
        }
    }
    reps.forEach { rep ->
        Row(
            Modifier.fillMaxWidth().clickable { onSelect(rep.index) }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rep ${rep.index}", color = if (rep.index == selectedIndex) DangerRed else TextHigh, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f))
            Text(if (hidden) "—" else "${formatSpeed(rep.analysis.meanConcentricVelocityMs)} m/s", color = NeonGreen, fontSize = 14.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1.1f))
            Text(if (hidden) "—" else "≈%.2f".format(rep.analysis.peakVelocityMs), color = TextMuted, fontSize = 14.sp, modifier = Modifier.weight(0.9f))
            Text(if (hidden) "—" else "%.0f cm".format(rep.analysis.rangeOfMotionCm), color = TextMuted, fontSize = 14.sp, modifier = Modifier.weight(0.8f))
            Text(rep.analysis.metrics?.takeIf { !hidden }?.eccentricDurationMs?.let(::loweringTime) ?: "—", color = TextMuted, fontSize = 14.sp, modifier = Modifier.weight(0.7f))
        }
    }
}

/** Mean concentric velocity per rep — bars + a connecting line so the drop across the set is obvious. */
@Composable
private fun VelocityDropChart(meanVels: List<Float>, modifier: Modifier = Modifier) {
    if (meanVels.isEmpty()) return
    val maxV = meanVels.max().coerceAtLeast(0.01f)
    Canvas(modifier) {
        val n = meanVels.size
        val gap = 6.dp.toPx()
        val barW = ((size.width - gap * (n + 1)) / n).coerceAtLeast(1f)
        val usableH = size.height * 0.9f
        fun barX(i: Int) = gap + i * (barW + gap)
        meanVels.forEachIndexed { i, v ->
            val h = (v / maxV) * usableH
            drawRect(color = VideoColors.Gold.copy(alpha = 0.55f), topLeft = Offset(barX(i), size.height - h), size = Size(barW, h))
        }
        val path = Path()
        meanVels.forEachIndexed { i, v ->
            val cx = barX(i) + barW / 2f
            val cy = size.height - (v / maxV) * usableH
            if (i == 0) path.moveTo(cx, cy) else path.lineTo(cx, cy)
        }
        drawPath(path, VideoColors.Orange, style = Stroke(width = 2.dp.toPx()))
    }
}

/**
 * The tracked marker path drawn over the calibration frame — the user's own at-a-glance check that
 * tracking actually followed the bar. A clean, roughly-vertical line means good tracking; a jagged
 * or teleporting line means the tracker latched onto the wrong thing and the numbers shouldn't be
 * trusted. Start = green, end = red.
 */
@Composable
private fun TrackedPathPreview(frame: Bitmap, samples: List<BarPathSample>, modifier: Modifier = Modifier) {
    var boxWidthPx by remember { mutableStateOf(1f) }
    var boxHeightPx by remember { mutableStateOf(1f) }

    Box(
        modifier
            .aspectRatio(frame.width.toFloat() / frame.height.toFloat())
            .onSizeChanged { size -> boxWidthPx = size.width.toFloat(); boxHeightPx = size.height.toFloat() }
    ) {
        Image(bitmap = frame.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val scaleX = boxWidthPx / frame.width
            val scaleY = boxHeightPx / frame.height
            val points = samples.map { Offset(it.xPx.toFloat() * scaleX, it.yPx.toFloat() * scaleY) }

            for (i in 0 until points.size - 1) {
                drawLine(
                    color = VideoColors.Gold.copy(alpha = 0.75f),
                    start = points[i], end = points[i + 1],
                    strokeWidth = 4f
                )
            }
            points.firstOrNull()?.let { drawCircle(color = VideoColors.Gold, radius = 8f, center = it) }
            points.lastOrNull()?.let { drawCircle(color = VideoColors.Red, radius = 8f, center = it) }
        }
    }
}
