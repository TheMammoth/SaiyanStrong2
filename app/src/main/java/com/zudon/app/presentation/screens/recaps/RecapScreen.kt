package com.zudon.app.presentation.screens.recaps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.FastestRep
import com.zudon.app.domain.model.MilestoneHit
import com.zudon.app.domain.model.Recap
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.util.RecapCalculator
import com.zudon.app.domain.util.powerText
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.HiddenShareCard
import com.zudon.app.presentation.components.LiftScene
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.ProgressBar
import com.zudon.app.presentation.components.RowLine
import com.zudon.app.presentation.components.SHARE_CARD_HEIGHT_PX
import com.zudon.app.presentation.components.SHARE_CARD_WIDTH_PX
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.ShareCardCapture
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.SpeedLines
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.screens.recaps.opening.OpeningScreen
import com.zudon.app.presentation.screens.recaps.opening.OpeningUiState
import com.zudon.app.presentation.screens.recaps.opening.OpeningViewModel
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.Slant
import com.zudon.app.util.WeightFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun RecapScreen(onBack: () -> Unit, viewModel: RecapViewModel = hiltViewModel(), openingViewModel: OpeningViewModel = hiltViewModel()) {
    val opening by openingViewModel.uiState.collectAsStateWithLifecycle()
    if (opening != OpeningUiState.Over) return OpeningScreen(opening, openingViewModel)
    val recap by viewModel.recap.collectAsStateWithLifecycle()
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    val video by viewModel.video.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val shareCard = remember { ShareCardCapture() }
    var shareStep by rememberSaveable { mutableStateOf<ShareStep?>(null) }
    val sharePicture: () -> Unit = { scope.launch { shareCard.capture()?.let(viewModel::onShare) } }
    val openSheet: (ShareStep) -> Unit = { step -> viewModel.onOpenShare(); shareStep = step }

    recap?.let { r -> HiddenShareCard(shareCard, SHARE_CARD_WIDTH_PX, SHARE_CARD_HEIGHT_PX) { RecapShareCard(r) } }

    RecapPage(recap, missing, video, onBack, openingViewModel::onPlayAgain, onShowVideo = { openSheet(ShareStep.VIDEO) }) {
        if (video == null) sharePicture() else openSheet(ShareStep.CHOICE)
    }

    val step = shareStep
    val shown = video
    if (step != null && shown != null) RecapShareSheet(
        step, shown,
        onPicture = { shareStep = null; sharePicture() }, onVideo = { shareStep = ShareStep.VIDEO },
        onMake = { if (shareCard.request == null) scope.launch { viewModel.onMakeVideo(shareCard.capture()) } }, onCancel = viewModel::onCancelVideo,
        onShare = viewModel::onShareVideo, onSave = viewModel::onSaveVideo, onDismiss = { shareStep = null }
    )
}

/** [recap] = null: still loading, or [missing]. */
@Composable
private fun RecapPage(
    recap: Recap?, missing: Boolean, video: RecapVideo?, onBack: () -> Unit, onPlayOpening: () -> Unit, onShowVideo: () -> Unit, onShare: () -> Unit
) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxSize().background(colors.paper).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = recap?.let { periodLabel(it.period) } ?: "Recap", onBack = onBack, horizontalPadding = 0.dp)
        when {
            recap != null -> {
                if (recap.sets > 0) SmallButton("Play the opening", onPlayOpening, Modifier.fillMaxWidth())
                RecapBody(recap)
                video?.let { VideoNotice(it, onShowVideo) }
                MangaButton("Share recap", onShare, Modifier.fillMaxWidth())
            }
            missing -> Text("This recap isn't available.", style = ZudonType.Body, color = colors.ink)
            else -> Text("Loading…", style = ZudonType.Body, color = colors.ink)
        }
    }
}

@Composable
private fun RecapBody(r: Recap) {
    val colors = LocalManga.current
    TotalsPanel(r)
    MangaPanel("recap power") {
        PanelTitle("Power")
        ValueRow("Earned", "+${powerText(r.power.earned)}", hint = "${powerText(r.power.totalAtEnd)} total", valueStyle = ZudonType.Number)
        if (r.power.stageAtStart != r.power.stage) {
            Text("New level: ${r.power.stageAtStart.label} → ${r.power.stage.label}!", style = ZudonType.Heading, color = colors.ink)
        }
        Text(powerProgressLabel(r.power), style = ZudonType.Body, color = colors.ink)
        ProgressBar(r.power.progress, Modifier.fillMaxWidth().padding(top = 6.dp))
    }
    if (r.liftBests.isNotEmpty()) MangaPanel("recap best", slant = Slant.LEFT) {
        PanelTitle("Best estimated 1RM")
        r.liftBests.forEach { best ->
            RowLine()
            ValueRow(best.exerciseName, WeightFormatter.formatOneRm(best.e1rmKg), hint = changeLabel(best.changeKg), valueStyle = ZudonType.Number)
        }
    }
    MangaPanel("recap speed") {
        PanelTitle("Bar speed")
        RowLine()
        val loss = r.avgSpeedLoss
        ValueRow(
            "Average speed loss (work sets)", loss?.let { "%.0f%%".format(Locale.US, it * 100) } ?: "—",
            hint = if (loss == null) "No analysed sets" else count(r.speedLossSets, "set"), valueStyle = ZudonType.Number
        )
        r.fastestReps.forEach { lift ->
            lift.byWeight.forEach { (kg, speed) ->
                RowLine()
                ValueRow("${lift.exerciseName}, ${WeightFormatter.format(kg)}", "%.2f m/s".format(Locale.US, speed), valueStyle = ZudonType.Number)
            }
        }
    }
    if (r.milestones.isNotEmpty()) MangaPanel("recap milestones", slant = Slant.LEFT) {
        PanelTitle("Milestones")
        r.milestones.forEach {
            RowLine()
            ValueRow("★ ${it.title}", shortDate(it.atMs))
        }
    }
}

@Composable
private fun PanelTitle(text: String) =
    Text(text, style = ZudonType.Title, color = LocalManga.current.ink, modifier = Modifier.padding(bottom = 8.dp))

/** The totals next to the best lift; red when the period has a PR. With big text only the box. */
@Composable
private fun TotalsPanel(r: Recap) {
    val colors = LocalManga.current
    val isPr = r.prCount > 0
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).cutBox("recap totals", if (isPr) colors.red else colors.panel, colors.ink, 4.dp, clip = true)
    ) {
        Box(Modifier.weight(1.5f).fillMaxHeight().heightIn(min = 170.dp), contentAlignment = Alignment.CenterStart) {
            SpeedLines(Modifier.matchParentSize(), if (isPr) FullColour.Line else colors.ink)
            Column(Modifier.padding(12.dp).cutBox("recap lifted", colors.panel, colors.ink).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text("You lifted", style = ZudonType.Body, color = colors.ink)
                FitText(WeightFormatter.formatVolume(r.volumeKg), ZudonType.Display, colors.ink)
                Text("${count(r.sessions, "session")}, ${count(r.sets, "set")}", style = ZudonType.Body, color = colors.ink)
                Text(count(r.prCount, "PR"), style = ZudonType.Title, color = colors.ink)
            }
        }
        if (!isBigText()) LiftScene(r.art(), isPr, Modifier.weight(1f).fillMaxHeight())
    }
}

private fun previewRecap(prCount: Int) = Recap(
    period = RecapPeriod(RecapKind.WEEK, 1_700_000_000_000, 1_700_600_000_000), sessions = 1, sets = 212, volumeKg = 86_400.0, prCount = prCount,
    liftBests = emptyList(), avgSpeedLoss = if (prCount == 0) null else 0.18, speedLossSets = 4,
    fastestReps = listOf(FastestRep("Close-grip bench press with a pause", listOf(100.0 to 0.41, 112.5 to 0.33))),
    power = RecapCalculator.powerProgress(14_290, 18_600),
    milestones = listOf(MilestoneHit("a", "250 kg deadlift", 1_700_000_000_000))
)

@ScreenPreviews
@Composable
private fun RecapPreview() = ZudonTheme { RecapPage(previewRecap(3), missing = false, RecapVideo.Making(40), {}, {}, {}, {}) }

@ScreenPreviews
@Composable
private fun RecapWithoutPrPreview() = ZudonTheme { RecapPage(previewRecap(0), missing = false, null, {}, {}, {}, {}) }
