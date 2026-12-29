package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios
import com.zudon.app.domain.util.RepTiming
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaSlider
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.rememberRepClock
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** Slider range for each ratio — a first-pass default centered on the 4 fixed archetypes'
 * existing values; adjust if it turns out too tight or too loose once tried. Thigh/shank widened
 * (per user feedback that the default range felt too subtle) so a full drag visibly changes
 * proportions rather than nudging them. */
private object RatioRanges {
    val thigh = 0.14f..0.32f
    val shank = 0.16f..0.34f
    val torso = 0.20f..0.36f
    val shoulderHalf = 0.06f..0.14f
    val hipHalf = 0.05f..0.14f
    val footLen = 0.06f..0.16f
}

@Composable
fun CustomProportionsScreen(
    onBack: () -> Unit,
    onSaved: (LiftType) -> Unit,
    viewModel: CustomProportionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CustomProportionsContent(
        uiState = uiState,
        onBack = onBack,
        onThighChanged = viewModel::onThighRatioChanged,
        onShankChanged = viewModel::onShankRatioChanged,
        onTorsoChanged = viewModel::onTorsoRatioChanged,
        onShoulderChanged = viewModel::onShoulderHalfRatioChanged,
        onHipChanged = viewModel::onHipHalfRatioChanged,
        onFootChanged = viewModel::onFootLenRatioChanged,
        onSave = { viewModel.onSave(); onSaved(uiState.lift) },
        onLiftSelected = viewModel::onLiftSelected
    )
}

@Composable
fun CustomProportionsContent(
    uiState: CustomProportionsViewModel.UiState,
    onBack: () -> Unit,
    onThighChanged: (Float) -> Unit,
    onShankChanged: (Float) -> Unit,
    onTorsoChanged: (Float) -> Unit,
    onShoulderChanged: (Float) -> Unit,
    onHipChanged: (Float) -> Unit,
    onFootChanged: (Float) -> Unit,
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
        picture = { uiState.motion?.let { OneMan(it, clock) } },
        slider = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasNumbersUnderHim) uiState.motion?.let { ManNumbersRow(it, clock) }
                ManControls(clock, uiState.phaseTicks)
            }
        },
        below = {
            if (!hasNumbersUnderHim) uiState.motion?.let { ManNumbersRow(it, clock) }
            RatioSlider("Femur (thigh)", uiState.ratios.thighRatio, RatioRanges.thigh, onThighChanged)
            RatioSlider("Shin (shank)", uiState.ratios.shankRatio, RatioRanges.shank, onShankChanged)
            RatioSlider("Torso", uiState.ratios.torsoRatio, RatioRanges.torso, onTorsoChanged)
            RatioSlider("Shoulder width", uiState.ratios.shoulderHalfRatio, RatioRanges.shoulderHalf, onShoulderChanged)
            RatioSlider("Hip width", uiState.ratios.hipHalfRatio, RatioRanges.hipHalf, onHipChanged)
            RatioSlider("Foot length", uiState.ratios.footLenRatio, RatioRanges.footLen, onFootChanged)
            Text(
                "Wider hips = a wider stance. The shoulder width can't be seen from the side.",
                style = ZudonType.Small, color = LocalManga.current.muted
            )
            MangaButton(if (uiState.justSaved) "Saved ✓" else "Save", onSave, Modifier.fillMaxWidth(), seed = "save proportions")
        }
    )
}

@Composable
private fun RatioSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) =
    MangaSlider(label, value, range, onValueChange, text = "%.3f".format(value))

@StickmanPreviews
@Composable
private fun CustomProportionsPreview() {
    ZudonTheme {
        CustomProportionsContent(
            uiState = CustomProportionsViewModel.UiState(
                ratios = LimbRatios(
                    thighRatio = 0.25f, shankRatio = 0.25f, torsoRatio = 0.29f, headNeckRatio = 0.16f,
                    footLenRatio = 0.10f, shoulderHalfRatio = 0.09f, hipHalfRatio = 0.07f,
                    kneeHalfRatio = 0.05f, ankleHalfRatio = 0.045f, barRiseRatio = 0.04f, gripHalfRatio = 0.12f
                ),
                motion = previewMotion,
                phaseTicks = previewTicks,
                isLoading = false
            ),
            onBack = {}, onThighChanged = {}, onShankChanged = {},
            onTorsoChanged = {}, onShoulderChanged = {}, onHipChanged = {}, onFootChanged = {}, onSave = {}
        )
    }
}
