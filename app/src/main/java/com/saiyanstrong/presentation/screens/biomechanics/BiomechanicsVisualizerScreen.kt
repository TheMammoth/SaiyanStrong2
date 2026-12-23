package com.saiyanstrong.presentation.screens.biomechanics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.presentation.theme.SaiyanTheme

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
    Column(modifier = Modifier.fillMaxSize().background(MatteBlack)) {
        ScreenHeader(title = "${uiState.liftName}: ${uiState.archetypeName}", onBack = onBack)

        if (uiState.styles.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SaiyanChip("No style", selected = uiState.styleId == null, onClick = { onStyleSelected(null) })
                uiState.styles.forEach { style ->
                    SaiyanChip(style.name, selected = style.id == uiState.styleId, onClick = { onStyleSelected(style.id) })
                }
            }
        }

        if (uiState.compareNodes.isEmpty()) {
            StickmanCanvas(
                nodes = uiState.nodes,
                modifier = Modifier.fillMaxWidth().weight(0.6f)
            )
        } else {
            Row(Modifier.fillMaxWidth().weight(0.6f), verticalAlignment = Alignment.CenterVertically) {
                listOf(uiState.nodes, uiState.compareNodes).forEachIndexed { index, nodes ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(uiState.names.getOrElse(index) { "" }, color = TextHigh, fontSize = 13.sp)
                        StickmanCanvas(nodes = nodes, modifier = Modifier.aspectRatio(1f))
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Slider(
                value = uiState.sliderProgress,
                onValueChange = onSliderChanged,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = NeonGreen, activeTrackColor = NeonGreen)
            )
            // Rep timeline: the slider now spans a whole rep (standing → bottom → ascent → standing),
            // so a two-label row no longer describes it. Phase ticks mark the milestones instead.
            if (uiState.phaseTicks.isNotEmpty()) {
                PhaseTickBar(ticks = uiState.phaseTicks)
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Standing", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Text("Bottom", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(0.4f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            uiState.demand?.let { demand ->
                item { JointDemandPanel(demand, onLoadStep, onCompareStyle, Modifier.padding(top = 8.dp)) }
            }
            item {
                Text(
                    "What's happening mechanically",
                    color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }
            items(uiState.mechanicalFacts) { fact ->
                Text("•  $fact", color = TextHigh, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            if (uiState.irrelevantCue.isNotEmpty()) {
                item { HorizontalDivider(color = SaiyanGray, modifier = Modifier.padding(vertical = 8.dp)) }
                item {
                    Text("Coaching cue that doesn't apply here", color = PowerAmber, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
                item {
                    Text(
                        uiState.irrelevantCue,
                        color = TextHigh,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                    )
                }
                item { HorizontalDivider(color = SaiyanGray, modifier = Modifier.padding(bottom = 8.dp)) }
                item {
                    Text("Try this instead", color = DangerRed, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
                item {
                    Text(
                        uiState.stanceCue,
                        color = TextHigh,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                }
            }
            item {
                OutlinedButton(onClick = onCompare, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    Text("Compare with another build →", fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }
    }
}

/** Marks the rep-timeline milestones (STAND / PARALLEL / BOTTOM / GRIND / STAND) under the
 * slider. Drawn via a single Canvas so tick lines and centered labels position exactly on each
 * fraction; edge labels are nudged inward by half their measured width so they don't clip. */
@Composable
private fun PhaseTickBar(ticks: List<BiomechanicsVisualizerViewModel.PhaseTick>) {
    val density = LocalDensity.current
    val labelArgb = TextMuted.toArgb()
    val tickColor = NeonGreen
    val textSizePx = with(density) { 9.sp.toPx() }
    Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
        val w = size.width
        val paint = android.graphics.Paint().apply {
            color = labelArgb
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = textSizePx
            isAntiAlias = true
            isFakeBoldText = true
        }
        val tickBottom = 6.dp.toPx()
        val textBaseline = 20.dp.toPx()
        ticks.forEach { tick ->
            val x = (tick.fraction * w).coerceIn(0f, w)
            drawLine(
                color = tickColor,
                start = Offset(x, 0f),
                end = Offset(x, tickBottom),
                strokeWidth = 1.5.dp.toPx()
            )
            val half = paint.measureText(tick.label) / 2f
            val textX = x.coerceIn(half, (w - half).coerceAtLeast(half))
            drawContext.canvas.nativeCanvas.drawText(tick.label, textX, textBaseline, paint)
        }
    }
}

@PreviewLightDark
@Composable
private fun BiomechanicsVisualizerPreview() {
    SaiyanTheme {
        BiomechanicsVisualizerContent(
            uiState = BiomechanicsVisualizerViewModel.UiState(
                archetypeName = "Long Femur",
                liftName = "Squat",
                mechanicalFacts = listOf(
                    "Forward torso lean is greater than standard. This is structurally necessary, not a form error.",
                    "Knee travel is more forward to keep the bar over mid-foot.",
                    "Hip crease reaches parallel later in the descent arc."
                ),
                stanceCue = "Lifters with this structure typically find a stance slightly wider than hip-width works well.",
                irrelevantCue = "\"Keep your torso upright\" → With long femurs, an upright torso moves the bar forward of mid-foot.",
                isLoading = false
            ),
            onBack = {},
            onCompare = {},
            onSliderChanged = {}
        )
    }
}
