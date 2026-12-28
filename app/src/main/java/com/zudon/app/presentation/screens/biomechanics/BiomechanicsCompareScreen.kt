package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.Archetype
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.SideManPicture
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.rememberRepClock
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

private val TICKS = listOf(
    BiomechanicsVisualizerViewModel.PhaseTick(0f, "Start"), BiomechanicsVisualizerViewModel.PhaseTick(1f, "End of rep")
)

private typealias Figure = @Composable (BiomechanicsCompareViewModel.CompareEntry, Modifier) -> Unit
private typealias Caption = @Composable (BiomechanicsCompareViewModel.CompareEntry) -> Unit

@Composable
fun BiomechanicsCompareScreen(
    onBack: () -> Unit,
    viewModel: BiomechanicsCompareViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BiomechanicsCompareContent(uiState = uiState, onBack = onBack, onSliderChanged = viewModel::onSliderChanged, onChoice = viewModel::onChoice)
}

@Composable
fun BiomechanicsCompareContent(
    uiState: BiomechanicsCompareViewModel.UiState,
    onBack: () -> Unit,
    onSliderChanged: (Float) -> Unit,
    onChoice: (Archetype) -> Unit = {}
) {
    val clock = rememberRepClock(uiState.stillProgress, runs = uiState.hasMan)
    // Everybody at the same scale.
    val viewCm = remember(uiState.entries) { viewOf(uiState.entries.mapNotNull { it.motion }) }
    val figure = @Composable { entry: BiomechanicsCompareViewModel.CompareEntry, modifier: Modifier ->
        if (entry.motion != null) SideManPicture(entry.motion, clock, modifier, hasLevers = true, viewCm = viewCm)
        else StickmanCanvas(entry.nodes, modifier = modifier)
    }
    val caption = @Composable { entry: BiomechanicsCompareViewModel.CompareEntry -> entry.motion?.let { ManCaption(it, clock) } ?: Unit }
    StickmanLayout(
        title = "Compare builds",
        onBack = onBack,
        choices = if (uiState.choices.isEmpty()) null else {
            { BuildChoice(uiState.choices, uiState.choice, onChoice) }
        },
        picture = { sideways -> if (sideways) SidewaysCells(uiState.entries, figure, caption) else UprightCells(uiState.entries, figure, caption) },
        slider = { if (uiState.hasMan) ManControls(clock, TICKS) else RepSlider(uiState.sliderProgress, onSliderChanged, TICKS) }
    )
}

@Composable
private fun BuildChoice(choices: List<Archetype>, choice: Archetype?, onChoice: (Archetype) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = ZudonSpacing.Screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        choices.forEach { build ->
            ZudonChip(build.displayName(), build == choice, { onChoice(build) }, Modifier.minimumInteractiveComponentSize())
        }
    }
}

/** Two next to each other, as high as they are; it scrolls when they don't fit. */
@Composable
private fun UprightCells(entries: List<BiomechanicsCompareViewModel.CompareEntry>, figure: Figure, caption: Caption) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(entries.size.coerceIn(1, 2)),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp)
    ) {
        items(entries) { entry ->
            CompareCell(entry, Modifier.fillMaxWidth()) {
                figure(entry, Modifier.fillMaxWidth().height(if (entry.motion != null) 200.dp else 160.dp))
                caption(entry)
            }
        }
    }
}

/** All of them share the height, each in a square, so the bodies aren't stretched. */
@Composable
private fun SidewaysCells(entries: List<BiomechanicsCompareViewModel.CompareEntry>, figure: Figure, caption: Caption) {
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                row.forEach { entry ->
                    CompareCell(entry, Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            figure(entry, if (entry.motion != null) Modifier.fillMaxSize() else Modifier.aspectRatio(1f))
                        }
                        // Four of them share the height: no room for a text.
                        if (entries.size <= 2) caption(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareCell(
    entry: BiomechanicsCompareViewModel.CompareEntry, modifier: Modifier, stickman: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalManga.current
    Column(modifier.padding(4.dp).cutBox(entry.archetype.name, colors.panel, colors.ink, 2.dp, inkRoom = InkRoom.Tight).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(entry.archetype.displayName(), style = ZudonType.Body, color = colors.ink)
        stickman()
    }
}

@Composable
private fun ComparePreview(entries: List<Archetype>, choices: List<Archetype> = emptyList()) = ZudonTheme {
    BiomechanicsCompareContent(
        uiState = BiomechanicsCompareViewModel.UiState(
            entries = entries.map { BiomechanicsCompareViewModel.CompareEntry(it, previewMotion) }, hasMan = true,
            isLoading = false, sliderProgress = 0.4f, choices = choices, choice = choices.firstOrNull()
        ),
        onBack = {},
        onSliderChanged = {}
    )
}

@StickmanPreviews
@Composable
private fun CompareAllPreview() = ComparePreview(Archetype.FIXED)

@StickmanPreviews
@Composable
private fun CompareMePreview() = ComparePreview(listOf(Archetype.ME, Archetype.LONG_FEMUR), Archetype.FIXED)
