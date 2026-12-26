package com.saiyanstrong.presentation.screens.body

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.util.BodyField
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.MangaTextField
import com.saiyanstrong.presentation.components.ProgressBar
import com.saiyanstrong.presentation.components.RowLine
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BodyMeasurementsScreen(
    onBack: () -> Unit,
    viewModel: BodyMeasurementsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val goBack = { if (viewModel.backLeavesScreen()) onBack() else viewModel.onBack() }
    BackHandler { goBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalManga.current.paper)
            .imePadding()
    ) {
        ScreenHeader(title = "BODY MEASUREMENTS", onBack = goBack)
        if (!state.loaded) return@Column
        val field = state.currentField
        if (field != null) {
            SetupStep(state, field, viewModel::onTextChange, viewModel::onNext, viewModel::onBack, viewModel::onSkip)
        } else {
            state.profile?.let { Summary(it, state.latestBodyweightKg, viewModel::startSetup) }
        }
    }
}

@Composable
private fun SetupStep(
    state: BodyMeasurementsUiState, field: BodyField,
    onTextChange: (String) -> Unit, onNext: () -> Unit, onBack: () -> Unit, onSkip: () -> Unit
) {
    val colors = LocalManga.current
    val steps = state.steps.orEmpty()
    val isLast = state.stepIndex == steps.lastIndex
    val focus = remember(field) { FocusRequester() }
    LaunchedEffect(field) { runCatching { focus.requestFocus() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Step ${state.stepIndex + 1} of ${steps.size}", style = SaiyanType.Small, color = colors.muted)
            if (steps.isNotEmpty()) ProgressBar((state.stepIndex + 1f) / steps.size, Modifier.fillMaxWidth())
        }
        Text(
            if (field.required) field.label else "${field.label} (optional)",
            style = SaiyanType.Title, color = colors.ink
        )
        Text(field.instruction(), style = SaiyanType.Body, color = colors.ink)
        // Until the measuring videos exist.
        Text("Video guide coming soon", style = SaiyanType.Small, color = colors.muted)
        MangaTextField(
            value = state.texts[field].orEmpty(),
            onValueChange = onTextChange,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = "${field.label} (${field.unit})",
            isError = state.error != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = if (isLast) ImeAction.Done else ImeAction.Next
            ),
            keyboardActions = KeyboardActions(onAny = { onNext() }),
            textStyle = SaiyanType.MovingNumber
        )
        state.error?.let { Text("! $it", style = SaiyanType.Small, color = colors.redText) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.stepIndex > 0) {
                SecondaryButton(text = "Back", onClick = onBack, modifier = Modifier.weight(1f))
            }
            MangaButton(if (isLast) "Save" else "Next", onNext, Modifier.weight(1f), seed = "next")
        }
        if (!field.required) {
            SmallButton("Skip this one", onSkip, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun Summary(profile: BodyProfile, bodyweightKg: Double?, onMeasureAgain: () -> Unit) {
    val date = remember(profile.measuredAtMs) {
        SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(profile.measuredAtMs))
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Measured $date", style = SaiyanType.Small, color = LocalManga.current.muted)
        MangaPanel("body summary") {
            MeasurementRow("Height", profile.heightCm)
            MeasurementRow("Knee height", profile.kneeHeightCm)
            MeasurementRow("Hip height", profile.hipHeightCm)
            MeasurementRow("Hip height in the squat", profile.squatHipCm)
            MeasurementRow("Knee travel in the squat", profile.kneeTravelCm)
            MeasurementRow("Knuckle height", profile.knuckleHeightCm)
            MeasurementRow("Shoulder height", profile.shoulderHeightCm)
            MeasurementRow("Upper arm", profile.upperArmCm)
            MeasurementRow("Forearm", profile.forearmCm)
            if (profile.calfRangeCm == null && profile.footLeverCm != null) MeasurementRow("Foot lever", profile.footLeverCm)
            else MeasurementRow("Calf range", profile.calfRangeCm)
            MeasurementRow("Curl range", profile.curlRangeCm)
            ValueRow("Bodyweight (latest log)", bodyweightKg?.let { WeightFormatter.format(it) } ?: "—", valueStyle = SaiyanType.Number)
        }
        Text(
            "These set the lift distance for your work numbers. Anything you skip uses an estimate from your height.",
            style = SaiyanType.Small, color = LocalManga.current.muted
        )
        MangaButton("Measure again", onMeasureAgain, Modifier.fillMaxWidth())
    }
}

@Composable
private fun MeasurementRow(label: String, valueCm: Double?) {
    ValueRow(label, valueCm?.let { "${formatCm(it)} cm" } ?: "—", valueStyle = SaiyanType.Number)
    RowLine()
}

internal fun formatCm(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(Locale.US, value)

@ScreenPreviews
@Composable
private fun SetupStepPreview() = SaiyanTheme {
    Column(Modifier.background(LocalManga.current.paper)) {
        ScreenHeader(title = "BODY MEASUREMENTS", onBack = {})
        SetupStep(
            BodyMeasurementsUiState(steps = BodyField.entries, stepIndex = 4, error = "Enter a number between 15 and 85 cm."),
            BodyField.SQUAT_HIP, {}, {}, {}, {}
        )
    }
}

@ScreenPreviews
@Composable
private fun BodySummaryPreview() = SaiyanTheme {
    Column(Modifier.background(LocalManga.current.paper)) {
        ScreenHeader(title = "BODY MEASUREMENTS", onBack = {})
        Summary(BodyProfile(measuredAtMs = 1_700_000_000_000, heightCm = 180.0, kneeHeightCm = 51.5), bodyweightKg = 102.5) {}
    }
}
