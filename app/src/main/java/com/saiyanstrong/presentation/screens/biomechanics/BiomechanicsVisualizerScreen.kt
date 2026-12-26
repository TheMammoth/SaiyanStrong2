package com.saiyanstrong.presentation.screens.biomechanics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.NodePosition
import com.saiyanstrong.domain.util.JointDemand
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Slant

/** Until the lift is loaded. */
private val START_AND_BOTTOM = listOf(
    BiomechanicsVisualizerViewModel.PhaseTick(0f, "Standing"), BiomechanicsVisualizerViewModel.PhaseTick(1f, "Bottom")
)

@Composable
fun BiomechanicsVisualizerScreen(
    onBack: () -> Unit,
    onCompare: () -> Unit,
    viewModel: BiomechanicsVisualizerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BiomechanicsVisualizerContent(
        uiState = uiState,
        onBack = onBack,
        onCompare = onCompare,
        onSliderChanged = viewModel::onSliderChanged,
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
    onSliderChanged: (Float) -> Unit,
    onStyleSelected: (Long?) -> Unit = {},
    onCompareStyle: (Long?) -> Unit = {},
    onLoadStep: (Double) -> Unit = {}
) {
    StickmanLayout(
        title = "${uiState.liftName}: ${uiState.archetypeName}",
        onBack = onBack,
        choices = if (uiState.styles.isEmpty()) null else {
            { StyleChoice(uiState.styles, uiState.styleId, onStyleSelected) }
        },
        picture = { sideways ->
            when {
                uiState.compareNodes.isNotEmpty() -> TwoStickmen(uiState.nodes, uiState.compareNodes, uiState.names)
                // A square, so the body isn't stretched.
                sideways -> StickmanCanvas(nodes = uiState.nodes, modifier = Modifier.aspectRatio(1f))
                else -> StickmanCanvas(nodes = uiState.nodes, modifier = Modifier.fillMaxSize())
            }
        },
        slider = { RepSlider(uiState.sliderProgress, onSliderChanged, uiState.phaseTicks.ifEmpty { START_AND_BOTTOM }) },
        below = {
            uiState.demand?.let { JointDemandPanel(it, onLoadStep, onCompareStyle) }
            FactsPanel(uiState.mechanicalFacts)
            if (uiState.irrelevantCue.isNotEmpty()) CuePanel(uiState.irrelevantCue, uiState.stanceCue)
            SecondaryButton("Compare with another build", onCompare, Modifier.fillMaxWidth())
        }
    )
}

@Composable
private fun StyleChoice(styles: List<LiftStyle>, styleId: Long?, onStyleSelected: (Long?) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = SaiyanSpacing.Screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SaiyanChip("No style", styleId == null, { onStyleSelected(null) }, Modifier.minimumInteractiveComponentSize())
        styles.forEach { style ->
            SaiyanChip(style.name, style.id == styleId, { onStyleSelected(style.id) }, Modifier.minimumInteractiveComponentSize())
        }
    }
}

@Composable
private fun TwoStickmen(first: List<NodePosition>, second: List<NodePosition>, names: List<String>) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        listOf(first, second).forEachIndexed { index, nodes ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    names.getOrElse(index) { "" }, style = SaiyanType.Body, color = LocalManga.current.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                StickmanCanvas(nodes = nodes, modifier = Modifier.weight(1f, fill = false).aspectRatio(1f))
            }
        }
    }
}

@Composable
private fun FactsPanel(facts: List<String>) {
    val colors = LocalManga.current
    MangaPanel("facts", slant = Slant.LEFT) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("What's happening mechanically", style = SaiyanType.Heading, color = colors.ink)
            facts.forEach { fact ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", style = SaiyanType.Body, color = colors.ink)
                    Text(fact, style = SaiyanType.Body, color = colors.ink)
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
            Text("Coaching cue that doesn't apply here", style = SaiyanType.Heading, color = colors.ink)
            Text(irrelevantCue, style = SaiyanType.Body, color = colors.muted)
            Text("Try this instead", style = SaiyanType.Heading, color = colors.ink, modifier = Modifier.padding(top = 12.dp))
            Text(stanceCue, style = SaiyanType.Body, color = colors.ink)
        }
    }
}

@Composable
private fun PreviewPage(uiState: BiomechanicsVisualizerViewModel.UiState) = SaiyanTheme {
    BiomechanicsVisualizerContent(uiState = uiState, onBack = {}, onCompare = {}, onSliderChanged = {})
}

@StickmanPreviews
@Composable
private fun BiomechanicsVisualizerPreview() = PreviewPage(
    BiomechanicsVisualizerViewModel.UiState(
        archetypeName = "Long Femur",
        liftName = "Squat",
        nodes = previewNodes,
        phaseTicks = previewTicks,
        sliderProgress = 0.4f,
        mechanicalFacts = listOf(
            "Forward torso lean is greater than standard. This is structurally necessary, not a form error.",
            "Knee travel is more forward to keep the bar over mid-foot.",
            "Hip crease reaches parallel later in the descent arc."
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
        nodes = previewNodes,
        compareNodes = previewNodes,
        names = listOf("Low bar with a wide stance", "High bar"),
        phaseTicks = previewTicks,
        sliderProgress = 0.5f,
        styles = listOf(
            LiftStyle(id = 1, exerciseId = 1, name = "Low bar with a wide stance"), LiftStyle(id = 2, exerciseId = 1, name = "High bar")
        ),
        styleId = 1,
        demand = previewDemand,
        mechanicalFacts = listOf("The bar moves 62 cm here. The app uses 61 cm (tape)."),
        isLoading = false
    )
)

internal val previewDemand get() = DemandUi(
    loadKg = 142.5,
    shares = listOf(DemandShare("Low bar with a wide stance", 58, 67), DemandShare("High bar", 52, 52)),
    now = JointDemand(hipNm = 512.0, kneeNm = 334.0, backNm = 478.0),
    notes = listOf("To say which one uses the hips more, both need their own knee travel."),
    compareOptions = listOf(LiftStyle.NONE_ID to "No style", 2L to "High bar"),
    compareId = 2L
)
