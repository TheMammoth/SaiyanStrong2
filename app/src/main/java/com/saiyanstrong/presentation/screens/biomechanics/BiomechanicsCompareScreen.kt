package com.saiyanstrong.presentation.screens.biomechanics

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

private val TICKS = listOf(
    BiomechanicsVisualizerViewModel.PhaseTick(0f, "Start"), BiomechanicsVisualizerViewModel.PhaseTick(1f, "End of rep")
)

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
    StickmanLayout(
        title = "Compare builds",
        onBack = onBack,
        choices = if (uiState.choices.isEmpty()) null else {
            { BuildChoice(uiState.choices, uiState.choice, onChoice) }
        },
        picture = { sideways -> if (sideways) SidewaysCells(uiState.entries) else UprightCells(uiState.entries) },
        slider = { RepSlider(uiState.sliderProgress, onSliderChanged, TICKS) }
    )
}

@Composable
private fun BuildChoice(choices: List<Archetype>, choice: Archetype?, onChoice: (Archetype) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = SaiyanSpacing.Screen),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        choices.forEach { build ->
            SaiyanChip(build.displayName(), build == choice, { onChoice(build) }, Modifier.minimumInteractiveComponentSize())
        }
    }
}

/** Two next to each other, as high as they are; it scrolls when they don't fit. */
@Composable
private fun UprightCells(entries: List<BiomechanicsCompareViewModel.CompareEntry>) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(entries.size.coerceIn(1, 2)),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp)
    ) {
        items(entries) { entry ->
            CompareCell(entry, Modifier.fillMaxWidth()) {
                StickmanCanvas(entry.nodes, modifier = Modifier.fillMaxWidth().height(160.dp))
            }
        }
    }
}

/** All of them share the height, each in a square, so the bodies aren't stretched. */
@Composable
private fun SidewaysCells(entries: List<BiomechanicsCompareViewModel.CompareEntry>) {
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                row.forEach { entry ->
                    CompareCell(entry, Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            StickmanCanvas(entry.nodes, modifier = Modifier.aspectRatio(1f))
                        }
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
    Column(modifier.padding(4.dp).cutBox(entry.archetype.name, colors.panel, colors.ink, 2.dp).padding(8.dp)) {
        Text(entry.archetype.displayName(), style = SaiyanType.Body, color = colors.ink)
        stickman()
    }
}

@Composable
private fun ComparePreview(entries: List<Archetype>, choices: List<Archetype> = emptyList()) = SaiyanTheme {
    BiomechanicsCompareContent(
        uiState = BiomechanicsCompareViewModel.UiState(
            entries = entries.map { BiomechanicsCompareViewModel.CompareEntry(it, previewNodes) },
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
