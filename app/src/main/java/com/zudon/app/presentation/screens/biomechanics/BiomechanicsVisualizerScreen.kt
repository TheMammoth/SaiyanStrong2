package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.util.JointDemand
import com.zudon.app.domain.util.TurnedMan
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.TurnedScene
import com.zudon.app.presentation.components.rememberRepClock
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.Slant

@Composable
fun BiomechanicsVisualizerScreen(
    onBack: () -> Unit,
    onCompare: () -> Unit,
    viewModel: BiomechanicsVisualizerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Only for the two presses, so nothing is read for the others.
    val scene = if (uiState.isTurned) hiltViewModel<TurnedManViewModel>().scene.collectAsStateWithLifecycle().value else null

    BiomechanicsVisualizerContent(
        uiState = uiState,
        scene = scene,
        onBack = onBack,
        onCompare = onCompare,
        onStyleSelected = viewModel::onStyleSelected,
        onCompareStyle = viewModel::onCompareSelected,
        onLoadStep = viewModel::onLoadStep
    )
}

@Composable
fun BiomechanicsVisualizerContent(
    uiState: BiomechanicsVisualizerViewModel.UiState,
    onBack: () -> Unit,
    onCompare: () -> Unit,
    scene: TurnedScene? = null,
    onStyleSelected: (Long?) -> Unit = {},
    onCompareStyle: (Long?) -> Unit = {},
    onLoadStep: (Double) -> Unit = {}
) {
    val clock = rememberRepClock(uiState.stillProgress)
    val hasNumbersUnderHim = hasRoomForNumbers()
    StickmanLayout(
        title = "${uiState.liftName}: ${uiState.archetypeName}",
        onBack = onBack,
        choices = if (uiState.styles.isEmpty()) null else {
            { StyleChoice(uiState.styles, uiState.styleId, onStyleSelected) }
        },
        picture = {
            if (uiState.isTurned) OneTurnedMan(scene, clock)
            else uiState.motion?.let { motion ->
                val other = uiState.compareMotion
                if (other != null) TwoMen(listOf(motion, other), uiState.names, clock) else OneMan(motion, clock)
            }
        },
        slider = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasNumbersUnderHim && uiState.compareMotion == null) uiState.motion?.let { ManNumbersRow(it, clock) }
                ManControls(clock, uiState.phaseTicks)
            }
        },
        below = {
            if (!hasNumbersUnderHim && uiState.compareMotion == null) uiState.motion?.let { ManNumbersRow(it, clock) }
            if (uiState.isAssumed) Text(
                "Depth and shin angle are assumed until you measure squat depth and knee travel.",
                style = ZudonType.Small, color = LocalManga.current.muted
            )
            uiState.demand?.let { JointDemandPanel(it, clock, onLoadStep, onCompareStyle) }
            FactsPanel(uiState.mechanicalFacts)
            if (uiState.irrelevantCue.isNotEmpty()) CuePanel(uiState.irrelevantCue, uiState.stanceCue)
            if (uiState.canCompare) SecondaryButton("Compare with another build", onCompare, Modifier.fillMaxWidth())
        }
    )
}

@Composable
private fun StyleChoice(styles: List<LiftStyle>, styleId: Long?, onStyleSelected: (Long?) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = ZudonSpacing.Screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ZudonChip("No style", styleId == null, { onStyleSelected(null) }, Modifier.minimumInteractiveComponentSize())
        styles.forEach { style ->
            ZudonChip(style.name, style.id == styleId, { onStyleSelected(style.id) }, Modifier.minimumInteractiveComponentSize())
        }
    }
}

@Composable
private fun FactsPanel(facts: List<String>) {
    val colors = LocalManga.current
    MangaPanel("facts", slant = Slant.LEFT) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("What's happening mechanically", style = ZudonType.Heading, color = colors.ink)
            facts.forEach { fact ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", style = ZudonType.Body, color = colors.ink)
                    Text(withNormalDegrees(fact), style = ZudonType.Body, color = colors.ink)
                }
            }
        }
    }
}

@Composable
private fun CuePanel(irrelevantCue: String, stanceCue: String) {
    val colors = LocalManga.current
    MangaPanel("cues") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Coaching cue that doesn't apply here", style = ZudonType.Heading, color = colors.ink)
            Text(irrelevantCue, style = ZudonType.Body, color = colors.muted)
            Text("Try this instead", style = ZudonType.Heading, color = colors.ink, modifier = Modifier.padding(top = 12.dp))
            Text(stanceCue, style = ZudonType.Body, color = colors.ink)
        }
    }
}

@Composable
private fun PreviewPage(uiState: BiomechanicsVisualizerViewModel.UiState) = ZudonTheme {
    BiomechanicsVisualizerContent(uiState = uiState, onBack = {}, onCompare = {})
}

@StickmanPreviews
@Composable
private fun BiomechanicsVisualizerPreview() = PreviewPage(
    BiomechanicsVisualizerViewModel.UiState(
        archetypeName = "Long Femur",
        liftName = "Squat",
        motion = previewMotion,
        phaseTicks = previewTicks,
        mechanicalFacts = listOf(
            "Forward torso lean is greater than standard. This is structurally necessary, not a form error.",
            "The hips sit further behind the bar line than the knees sit in front of it, so hips and back do more of the work.",
            "With the thighs level, the hips are further back than in every other build here."
        ),
        stanceCue = "Lifters with this structure typically find a stance slightly wider than hip-width works well.",
        irrelevantCue = "\"Keep your torso upright\" → With long femurs, an upright torso moves the bar forward of mid-foot.",
        isLoading = false
    )
)

@StickmanPreviews
@Composable
private fun MePreview() = PreviewPage(
    BiomechanicsVisualizerViewModel.UiState(
        archetypeName = "Me",
        liftName = "Squat",
        motion = previewMotion,
        compareMotion = previewMotion,
        names = listOf("Low bar with a wide stance", "High bar"),
        phaseTicks = previewTicks,
        styles = listOf(
            LiftStyle(id = 1, exerciseId = 1, name = "Low bar with a wide stance"), LiftStyle(id = 2, exerciseId = 1, name = "High bar")
        ),
        styleId = 1,
        demand = previewDemand,
        mechanicalFacts = listOf("The bar moves 62 cm here. The app uses 61 cm (tape)."),
        isLoading = false
    )
)

@StickmanPreviews
@Composable
private fun PressPreview() = PreviewPage(
    BiomechanicsVisualizerViewModel.UiState(
        archetypeName = "Me", liftName = "Bench Press", isTurned = true, phaseTicks = TurnedMan.ticks(LiftType.BENCH).asPhaseTicks(),
        mechanicalFacts = turnedFacts(LiftType.BENCH), isLoading = false
    )
)

internal val previewDemand get() = DemandUi(
    loadKg = 142.5,
    shares = listOf(DemandShare("Low bar with a wide stance", 58, 67), DemandShare("High bar", 52, 52)),
    at = { JointDemand(hipNm = 512.0, kneeNm = 334.0, backNm = 478.0) },
    notes = listOf("To say which one uses the hips more, both need their own knee travel."),
    compareOptions = listOf(LiftStyle.NONE_ID to "No style", 2L to "High bar"),
    compareId = 2L
)
