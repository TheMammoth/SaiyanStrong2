package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.util.Limb
import com.zudon.app.domain.util.RepTiming
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaSlider
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.rememberRepClock
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

@Composable
fun CustomProportionsScreen(
    onBack: () -> Unit,
    onSaved: (LiftType) -> Unit,
    viewModel: CustomProportionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Only when it's really saved: leaving the page would stop it.
    LaunchedEffect(uiState.justSaved) { if (uiState.justSaved) onSaved(uiState.lift) }

    CustomProportionsContent(
        uiState = uiState,
        onBack = onBack,
        onLengthChanged = viewModel::onLengthChanged,
        onBackToBalanced = viewModel::onBackToBalanced,
        onSave = viewModel::onSave,
        onLiftSelected = viewModel::onLiftSelected
    )
}

@Composable
fun CustomProportionsContent(
    uiState: CustomProportionsViewModel.UiState,
    onBack: () -> Unit,
    onLengthChanged: (Limb, Float) -> Unit,
    onBackToBalanced: () -> Unit,
    onSave: () -> Unit,
    onLiftSelected: (LiftType) -> Unit = {}
) {
    val clock = rememberRepClock(RepTiming.stillProgress(uiState.lift))
    val hasNumbersUnderHim = hasRoomForNumbers()
    StickmanLayout(
        title = "Custom proportions",
        onBack = onBack,
        choices = { LiftChips(uiState.lift, onLiftSelected, Modifier.padding(horizontal = ZudonSpacing.Screen)) },
        pictureShare = 0.45f,
        scrollsWhenLow = true,
        picture = { uiState.motion?.let { OneMan(it, clock) } },
        slider = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasNumbersUnderHim) uiState.motion?.let { ManNumbersRow(it, clock) }
                ManControls(clock, uiState.phaseTicks)
            }
        },
        below = {
            if (!hasNumbersUnderHim) uiState.motion?.let { ManNumbersRow(it, clock) }
            if (!uiState.isLoading) {
                lengthTexts(uiState.lift).forEach { (limb, text) ->
                    MangaSlider(
                        limb.label, limb.of(uiState.ratios), limb.range, { onLengthChanged(limb, it) },
                        text = "${limb.shownCm(uiState.ratios, uiState.heightCm)} cm", note = text
                    )
                }
                SecondaryButton("Back to balanced", onBackToBalanced, Modifier.fillMaxWidth())
                if (uiState.replacesSaved) {
                    Text("Save replaces your saved Custom.", style = ZudonType.Small, color = LocalManga.current.muted)
                }
                MangaButton(if (uiState.justSaved) "Saved ✓" else "Save", onSave, Modifier.fillMaxWidth(), seed = "save proportions")
            }
        }
    )
}

@StickmanPreviews
@Composable
private fun CustomProportionsPreview() {
    ZudonTheme {
        CustomProportionsContent(
            uiState = CustomProportionsViewModel.UiState(
                motion = previewMotion, phaseTicks = previewTicks, isLoading = false, replacesSaved = true
            ),
            onBack = {}, onLengthChanged = { _, _ -> }, onBackToBalanced = {}, onSave = {}
        )
    }
}
