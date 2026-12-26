package com.saiyanstrong.presentation.screens.recaps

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.FastestRep
import com.saiyanstrong.domain.model.MilestoneHit
import com.saiyanstrong.domain.model.PowerProgress
import com.saiyanstrong.domain.model.Recap
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.domain.model.RecapPeriod
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.HiddenShareCard
import com.saiyanstrong.presentation.components.LiftScene
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.ProgressBar
import com.saiyanstrong.presentation.components.RowLine
import com.saiyanstrong.presentation.components.SHARE_CARD_HEIGHT_PX
import com.saiyanstrong.presentation.components.SHARE_CARD_WIDTH_PX
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.ShareCardCapture
import com.saiyanstrong.presentation.components.SpeedLines
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.FullColour
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Slant
import com.saiyanstrong.util.WeightFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun RecapScreen(onBack: () -> Unit, viewModel: RecapViewModel = hiltViewModel()) {
    val recap by viewModel.recap.collectAsStateWithLifecycle()
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val shareCard = remember { ShareCardCapture() }

    recap?.let { r -> HiddenShareCard(shareCard, SHARE_CARD_WIDTH_PX, SHARE_CARD_HEIGHT_PX) { RecapShareCard(r) } }

    RecapPage(recap, missing, onBack) { scope.launch { shareCard.capture()?.let(viewModel::onShare) } }
}

/** [recap] = null: still loading, or [missing]. */
@Composable
private fun RecapPage(recap: Recap?, missing: Boolean, onBack: () -> Unit, onShare: () -> Unit) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxSize().background(colors.paper).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = recap?.let { periodLabel(it.period) } ?: "Recap", onBack = onBack, horizontalPadding = 0.dp)
        when {
            recap != null -> RecapBody(recap, onShare)
            missing -> Text("This recap isn't available.", style = SaiyanType.Body, color = colors.ink)
            else -> Text("Loading…", style = SaiyanType.Body, color = colors.ink)
        }
    }
}

@Composable
private fun RecapBody(r: Recap, onShare: () -> Unit) {
    val colors = LocalManga.current
    TotalsPanel(r)
    MangaPanel("recap power level") {
        PanelTitle("Power level")
        ValueRow("Earned", "+${"%,d".format(r.power.earned)}", hint = "${"%,d".format(r.power.totalAtEnd)} total", valueStyle = SaiyanType.Number)
        if (r.power.stageAtStart != r.power.stage) {
            Text("New stage: ${r.power.stageAtStart.label} → ${r.power.stage.label}!", style = SaiyanType.Heading, color = colors.ink)
        }
        Text(powerProgressLabel(r.power), style = SaiyanType.Body, color = colors.ink)
        ProgressBar(r.power.progress, Modifier.fillMaxWidth().padding(top = 6.dp))
    }
    if (r.liftBests.isNotEmpty()) MangaPanel("recap best", slant = Slant.LEFT) {
        PanelTitle("Best estimated 1RM")
        r.liftBests.forEach { best ->
            RowLine()
            ValueRow(best.exerciseName, WeightFormatter.formatOneRm(best.e1rmKg), hint = changeLabel(best.changeKg), valueStyle = SaiyanType.Number)
        }
    }
    MangaPanel("recap speed") {
        PanelTitle("Bar speed")
        RowLine()
        val loss = r.avgSpeedLoss
        ValueRow(
            "Average speed loss (work sets)", loss?.let { "%.0f%%".format(Locale.US, it * 100) } ?: "—",
            hint = if (loss == null) "No analysed sets" else count(r.speedLossSets, "set"), valueStyle = SaiyanType.Number
        )
        r.fastestReps.forEach { lift ->
            lift.byWeight.forEach { (kg, speed) ->
                RowLine()
                ValueRow("${lift.exerciseName}, ${WeightFormatter.format(kg)}", "%.2f m/s".format(Locale.US, speed), valueStyle = SaiyanType.Number)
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
    MangaButton("Share recap", onShare, Modifier.fillMaxWidth())
}

@Composable
private fun PanelTitle(text: String) =
    Text(text, style = SaiyanType.Title, color = LocalManga.current.ink, modifier = Modifier.padding(bottom = 8.dp))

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
            Column(Modifier.padding(12.dp).cutBox("recap lifted", colors.panel, colors.ink).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text("You lifted", style = SaiyanType.Body, color = colors.ink)
                FitText(WeightFormatter.formatVolume(r.volumeKg), SaiyanType.Display, colors.ink)
                Text("${count(r.sessions, "session")}, ${count(r.sets, "set")}", style = SaiyanType.Body, color = colors.ink)
                Text(count(r.prCount, "PR"), style = SaiyanType.Title, color = colors.ink)
            }
        }
        if (!isBigText()) LiftScene(r.art(), isPr, Modifier.weight(1f).fillMaxHeight())
    }
}

private fun previewRecap(prCount: Int) = Recap(
    period = RecapPeriod(RecapKind.WEEK, 1_700_000_000_000, 1_700_600_000_000), sessions = 1, sets = 212, volumeKg = 86_400.0, prCount = prCount,
    liftBests = emptyList(), avgSpeedLoss = if (prCount == 0) null else 0.18, speedLossSets = 4,
    fastestReps = listOf(FastestRep("Close-grip bench press with a pause", listOf(100.0 to 0.41, 112.5 to 0.33))),
    power = PowerProgress(4_310, 18_600, SaiyanStage.BASE, SaiyanStage.BASE, SaiyanStage.SSJ1, 0.62f),
    milestones = listOf(MilestoneHit("a", "250 kg deadlift", 1_700_000_000_000))
)

@ScreenPreviews
@Composable
private fun RecapPreview() = SaiyanTheme { RecapPage(previewRecap(3), missing = false, {}, {}) }

@ScreenPreviews
@Composable
private fun RecapWithoutPrPreview() = SaiyanTheme { RecapPage(previewRecap(0), missing = false, {}, {}) }
