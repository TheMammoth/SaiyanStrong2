package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.BuildConfig
import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.model.SeriesPoint
import com.zudon.app.domain.model.VelocityAtHeight
import com.zudon.app.domain.model.VelocityZone
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MeasurementConfidence
import com.zudon.app.domain.util.REASON_PHONE_MOVED
import com.zudon.app.presentation.components.DeleteButton
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.NumberWithUnit
import com.zudon.app.presentation.components.PrBadge
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.SectionTitle
import com.zudon.app.presentation.components.SegmentedChoice
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.Slant
import com.zudon.app.presentation.theme.VideoColors
import kotlin.math.PI
import kotlin.math.sin

/** What can be tapped in [ResultDetails]. */
internal class ResultDetailsActions(
    val onSelectRep: (index: Int) -> Unit,
    /** Null = there is no video. */
    val onPlayRep: ((LongRange) -> Unit)?,
    val onChangeSpeedLossLimit: (deltaPct: Int) -> Unit,
    val onToggleFacing: () -> Unit,
    val onCoachSummary: (index: Int) -> Unit,
    val onTogglePathColor: () -> Unit,
    val onReplay: () -> Unit,
    val onExportCsv: () -> Unit,
    val onShareRepCard: () -> Unit,
    val onSave: () -> Unit,
    /** Only for a saved result whose video isn't on this phone; over a video they are in its menu. */
    val onChangeLift: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onDismissNotice: () -> Unit = {},
)

internal const val NO_VIDEO_TEXT = "The video isn't on this phone."

/** The rep the user tapped, or the best one (the highest average speed). */
internal fun shownRep(reps: List<RepResult>, selectedIndex: Int?): RepResult? = reps.firstOrNull { it.index == selectedIndex } ?: bestRep(reps)

internal fun bestRep(reps: List<RepResult>): RepResult? = reps.maxByOrNull { it.analysis.meanConcentricVelocityMs }

/**
 * All numbers of a result. Everything about one rep is about the one that was tapped. In the sheet over the video, or
 * the whole result when there is no video ([positionMs] null): then with a picture of the path, the rep card and Save.
 */
@Composable
internal fun ResultDetails(uiState: BarPathCaptureUiState, selectedIndex: Int?, positionMs: (() -> Long)?, actions: ResultDetailsActions) {
    val reps = uiState.repResults
    val shown = shownRep(reps, selectedIndex) ?: return
    val analysis = shown.analysis
    val level = uiState.confidence?.level ?: ConfidenceLevel.GREEN
    val isWithBody = uiState.confidence?.armIsRuler == true
    val title = if (reps.size >= 2) repTitle(shown.index, bestRep(reps)?.index ?: shown.index) else null
    val hasVideo = positionMs != null
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        DetailsTop(uiState, level)
        if (uiState.isVideoMissing) {
            NoticeBox("$NO_VIDEO_TEXT These are the numbers of the best rep.", "no video")
            if (uiState.isChangingLift) LiftNoticeLine("Working…", onDismiss = null)
            else uiState.liftNotice?.let { LiftNoticeLine(it, actions.onDismissNotice) }
        }
        if (!hasVideo) uiState.calibrationFrame?.takeIf { uiState.trackedSamples.size >= 2 }?.let { TrackedPath(it, uiState.trackedSamples, if (isWithBody) "your belt" else "the bar") }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) SectionTitle(title)
            NumberTiles(analysis, level)
            HorsepowerBox(analysis.meanPowerWatts, level, uiState.hasWeight, title, isWithBody = isWithBody)
        }
        if (reps.size >= 2) {
            SpeedLossPanel(uiState.velocityLoss, level, uiState.velocityLossTargetPct, actions.onChangeSpeedLossLimit)
            RepRows(
                reps, shown.index, level, onSelect = { actions.onSelectRep(it.index) },
                onPlay = actions.onPlayRep?.let { play -> { rep ->
                    actions.onSelectRep(rep.index)
                    rep.analysis.metrics?.let { play(repPlayRange(it)) }
                } }
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(title ?: "The lift")
            ChartsPanel(reps, shown, level, positionMs)
            RepDetailsList(analysis, level, uiState.hasWeight, uiState.sidewaysView)
        }
        if (uiState.isBarInFront) Column {
            SectionTitle("You face")
            SegmentedChoice(listOf(false to "Left", true to "Right"), uiState.lifterFacesRight, { if (it != uiState.lifterFacesRight) actions.onToggleFacing() })
            Text(WRONG_SIDE_TEXT, style = ZudonType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(top = 8.dp))
        }
        CoachSummary(uiState, shown, level, actions.onCoachSummary)
        HowItWasMeasured(uiState)
        if (BuildConfig.DEBUG) uiState.filterTable?.let { FilterTablePanel(it, uiState.resultLabel) }
        if (hasVideo) PathColour(uiState, level, actions.onTogglePathColor)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (shown.trackedFrames.size >= 2 && uiState.videoPath != null && uiState.videoWidthPx > 0) {
                SecondaryButton("Replay with bar path", actions.onReplay, Modifier.fillMaxWidth())
            }
            if (!hasVideo && uiState.trackedFrames.size >= 2) SecondaryButton("Share rep card", actions.onShareRepCard, Modifier.fillMaxWidth())
            // Every tracked frame: positions, confidence, homography, height, speed.
            if (BuildConfig.DEBUG && uiState.trackedSamples.isNotEmpty()) TextButton(onClick = actions.onExportCsv, modifier = Modifier.fillMaxWidth()) {
                Text("Export CSV (debug)", style = ZudonType.Small, color = LocalManga.current.muted)
            }
            if (!hasVideo && !uiState.isReopened) MangaButton(
                if (uiState.isSaved) "Saving…" else "Save to set", actions.onSave, Modifier.fillMaxWidth(), enabled = !uiState.isSaved, seed = "save"
            )
            if (uiState.isVideoMissing) NoVideoButtons(uiState, actions)
        }
    }
}

@Composable
private fun NoVideoButtons(uiState: BarPathCaptureUiState, actions: ResultDetailsActions) {
    var asksDelete by rememberSaveable { mutableStateOf(false) }
    if (asksDelete) DeleteAnalysisDialog(isSaved = true, keepsVideo = false, onDelete = actions.onDelete, onDismiss = { asksDelete = false })
    if (!uiState.isInRunningWorkout) {
        SecondaryButton("Change exercise", actions.onChangeLift, Modifier.fillMaxWidth(), enabled = !uiState.isChangingLift)
    }
    DeleteButton("Delete analysis", { asksDelete = true }, Modifier.fillMaxWidth(), enabled = !uiState.isChangingLift)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsTop(uiState: BarPathCaptureUiState, level: ConfidenceLevel) {
    val colors = LocalManga.current
    var asksWhy by remember { mutableStateOf(false) }
    if (asksWhy) uiState.confidence?.let { ConfidenceSheet(it, onDismiss = { asksWhy = false }) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val name = uiState.liftName
        if (name != null) Text(name, style = ZudonType.Display, color = colors.ink)
        uiState.resultLabel?.let { Text(if (name != null) it.removePrefix("$name · ") else it, style = ZudonType.Body, color = colors.ink) }
        uiState.changeVsLastTime?.takeIf { level != ConfidenceLevel.RED }?.let { Text(it, style = ZudonType.Heading, color = colors.ink) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (uiState.confidence != null) ConfidenceChip(level, onClick = { asksWhy = true })
            uiState.prLabel?.let { PrBadge(it, Modifier.align(Alignment.CenterVertically)) }
        }
    }
}

@Composable
private fun NumberTiles(analysis: BarPathAnalysis, level: ConfidenceLevel) {
    val hidden = level == ConfidenceLevel.RED
    val tiles = listOf(
        Triple("Average speed", formatSpeed(analysis.meanConcentricVelocityMs), "m/s"),
        Triple("Peak speed, about", formatSpeed(analysis.peakVelocityMs), "m/s"),
        Triple("Range of motion", "%.1f".format(analysis.rangeOfMotionCm), "cm"),
    )
    val tile: @Composable (Triple<String, String, String>, Modifier) -> Unit = { (label, value, unit), modifier ->
        val colors = LocalManga.current
        Column(modifier.cutBox(label, colors.panel, colors.ink, inkRoom = InkRoom.Tight).padding(horizontal = 14.dp, vertical = 12.dp)) {
            NumberWithUnit(if (hidden) "—" else value, unit.takeIf { !hidden }, colors.ink)
            Text(if (level == ConfidenceLevel.AMBER) "$label, est." else label, style = ZudonType.Small, color = colors.muted)
        }
    }
    if (isBigText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { tiles.forEach { tile(it, Modifier.fillMaxWidth()) } }
    else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
    }
    if (hidden) Text(REASON_PHONE_MOVED, style = ZudonType.Small, color = LocalManga.current.ink)
}

@Composable
private fun ChartsPanel(reps: List<RepResult>, shown: RepResult, level: ConfidenceLevel, positionMs: (() -> Long)?) {
    val metrics = shown.analysis.metrics ?: return
    if (level == ConfidenceLevel.RED) {
        WarningBox("No height and speed charts: ${REASON_PHONE_MOVED.replaceFirstChar { it.lowercase() }}.", "no charts")
        return
    }
    var showsAll by rememberSaveable { mutableStateOf(false) }
    val all = remember(reps) { reps.mapNotNull { it.analysis.metrics } }
    val drawn = remember(reps, shown, showsAll) { if (showsAll) all else listOf(metrics) }
    MangaPanel("charts") {
        HeightVelocityCharts(drawn, estimated = level == ConfidenceLevel.AMBER, positionMs)
        ChartWords(remember(drawn) { if (showsAll) chartWordsForAll(drawn) else chartWords(metrics) }, Modifier.padding(top = 12.dp))
        if (all.size >= 2) SmallButton(
            if (showsAll) "Only rep ${shown.index}" else "All reps", { showsAll = !showsAll }, Modifier.fillMaxWidth().padding(top = 12.dp), seed = "all reps"
        )
    }
}

/** Coach tier only. Nothing is sent until the user asks: the rep's numbers (no video) go to the summary function. */
@Composable
private fun CoachSummary(uiState: BarPathCaptureUiState, shown: RepResult, level: ConfidenceLevel, onAsk: (Int) -> Unit) {
    val summary = uiState.coachSummaries[shown.index]
    if (summary == null && (!uiState.isCoach || level == ConfidenceLevel.RED)) return
    val colors = LocalManga.current
    MangaPanel("coach summary") {
        Text(
            if (uiState.repResults.size >= 2) "Coach summary, rep ${shown.index}" else "Coach summary", style = ZudonType.Title, color = colors.ink,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        if (summary != null) Text(summary, style = ZudonType.Body, color = colors.ink)
        else {
            Text("Sends this rep's numbers (no video) to make the summary.", style = ZudonType.Body, color = colors.ink)
            SmallButton(
                if (uiState.coachSummaryLoading) "Getting the summary…" else "Get the summary", { onAsk(shown.index) },
                Modifier.fillMaxWidth().padding(top = 10.dp), enabled = !uiState.coachSummaryLoading, seed = "get summary"
            )
        }
    }
}

@Composable
private fun HowItWasMeasured(uiState: BarPathCaptureUiState) = MangaPanel("how it was measured", slant = Slant.LEFT) {
    val colors = LocalManga.current
    Text("How it was measured", style = ZudonType.Title, color = colors.ink, modifier = Modifier.padding(bottom = 6.dp))
    listOfNotNull(
        uiState.scaleLabel?.let { "Scale: $it" },
        uiState.confidence?.tiltDeg?.let(::tiltLabel),
        uiState.confidence?.phoneLean?.description()?.let { "$it · corrected" },
        "Average speed = lift height ÷ time from lift-off (${if (uiState.confidence?.armIsRuler == true) "belt" else "bar"} faster than 0.05 m/s) to the end of the lift.",
    ).forEach { Text(it, style = ZudonType.Small, color = colors.ink, modifier = Modifier.padding(vertical = 3.dp)) }
}

@Composable
private fun PathColour(uiState: BarPathCaptureUiState, level: ConfidenceLevel, onToggle: () -> Unit) = Column {
    SectionTitle("Path colour")
    SegmentedChoice(listOf(true to "Speed", false to "Single colour"), uiState.pathColorBySpeed, { if (it != uiState.pathColorBySpeed) onToggle() })
    val peakMs = uiState.repResults.mapNotNull { it.analysis.metrics }.maxOfOrNull { it.peakVelocity.velocityMs }
    if (uiState.pathColorBySpeed && level != ConfidenceLevel.RED && peakMs != null) SpeedLegend(peakMs, Modifier.padding(top = 10.dp))
}

/** The path over a still picture, to see at a glance if the app followed the bar. Gold = start, red = end. */
@Composable
private fun TrackedPath(frame: Bitmap, samples: List<BarPathSample>, followed: String) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("The path should follow $followed in a clean line.", style = ZudonType.Body, color = LocalManga.current.ink)
    Box(Modifier.align(Alignment.CenterHorizontally).heightIn(max = 280.dp).pictureFrame().aspectRatio(frame.width.toFloat() / frame.height)) {
        Image(bitmap = frame.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val points = samples.map { Offset(it.pictureXPx.toFloat() * size.width / frame.width, it.pictureYPx.toFloat() * size.height / frame.height) }
            for (i in 0 until points.size - 1) drawLine(VideoColors.Gold.copy(alpha = 0.75f), points[i], points[i + 1], strokeWidth = 4f)
            points.firstOrNull()?.let { drawCircle(VideoColors.Gold, radius = 8f, center = it) }
            points.lastOrNull()?.let { drawCircle(VideoColors.Red, radius = 8f, center = it) }
        }
    }
}

/** A rep for the previews. */
internal fun previewRep(index: Int, startMs: Long, meanMs: Double): RepResult {
    val series = (0..40).map { i ->
        val t = i / 40.0
        SeriesPoint(startMs + i * 40L, 0.58 * t * t * (3 - 2 * t), 0.3 * sin(PI * t) + 0.25 * sin(3 * PI * t).coerceAtLeast(-0.4), 0.0)
    }
    val metrics = RepMetrics(
        liftOffMs = startMs, concentricEndMs = startMs + 1600, romCm = 58.3, fullLockoutCm = 58.6, meanConcentricVelocityMs = meanMs,
        peakVelocity = VelocityAtHeight(0.55, 12.0, startMs + 280), stickingPoint = VelocityAtHeight(0.2, 29.0, startMs + 800),
        secondPeak = VelocityAtHeight(0.5, 47.0, startMs + 1320), driftMinCm = -1.8, driftMaxCm = 2.4,
        eccentricDurationMs = 1900, peakEccentricVelocityMs = 0.7, series = series, eccentricStartMs = startMs + 2000
    )
    return RepResult(index, BarPathAnalysis(0.55, meanMs, 1400.0, 662.0, 58.3, 2.4, VelocityZone.ABSOLUTE_STRENGTH, metrics), emptyList())
}

private val previewState = BarPathCaptureUiState(
    liftName = "Deadlift (Barbell)", isBarInFront = true, resultLabel = "Deadlift (Barbell) · Set 2/4 · Work · 200 kg × 3", changeVsLastTime = "+0.03 m/s vs 14 Dec",
    repResults = listOf(previewRep(1, 0, 0.41), previewRep(2, 4000, 0.37), previewRep(3, 8000, 0.34)), hasWeight = true, isCoach = true,
    confidence = MeasurementConfidence(ConfidenceLevel.AMBER, 2.0, 0.0, 120, tiltDeg = 12.0), velocityLoss = 0.17, scaleLabel = "1 px = 1.2 mm"
)

@Preview(name = "No video", widthDp = 390, heightDp = 2000)
@Composable
private fun NoVideoPreview() = ZudonTheme {
    ResultDetails(
        previewState.copy(repResults = listOf(previewRep(1, 0, 0.41)), isVideoMissing = true, isReopened = true), selectedIndex = null, positionMs = null,
        ResultDetailsActions({}, null, {}, {}, {}, {}, {}, {}, {}, {})
    )
}

@Preview(name = "Details", widthDp = 390, heightDp = 2600)
@Preview(name = "Small phone, big text", widthDp = 320, heightDp = 4200, fontScale = 1.5f)
@Preview(name = "On its side", widthDp = 640, heightDp = 2400)
@Composable
private fun ResultDetailsPreview() = AlwaysNight {
    ResultDetails(previewState, selectedIndex = 1, positionMs = { 700L }, ResultDetailsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}))
}
