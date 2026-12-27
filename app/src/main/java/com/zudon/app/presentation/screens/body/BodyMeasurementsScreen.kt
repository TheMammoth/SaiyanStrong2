package com.zudon.app.presentation.screens.body

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.util.ArmCheck
import com.zudon.app.domain.util.BodyField
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.MangaTextField
import com.zudon.app.presentation.components.ProgressBar
import com.zudon.app.presentation.components.RowLine
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BodyMeasurementsScreen(
    onBack: () -> Unit,
    /** True during the steps: they need the place of the bottom bar. */
    onMeasuring: (Boolean) -> Unit = {},
    viewModel: BodyMeasurementsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val goBack = { if (viewModel.backLeavesScreen()) onBack() else viewModel.onBack() }
    BackHandler { goBack() }
    val isMeasuring = state.currentField != null
    LaunchedEffect(isMeasuring) { onMeasuring(isMeasuring) }

    BoxWithConstraints(Modifier.fillMaxSize().background(LocalManga.current.paper).imePadding()) {
        // On its side the keyboard leaves too little height for the title.
        val hasTitle = !isOnItsSide() || maxHeight >= MinHeightWithTitle
        Column(Modifier.fillMaxSize()) {
            if (hasTitle) ScreenHeader(title = "BODY MEASUREMENTS", onBack = goBack)
            if (!state.loaded) return@Column
            val field = state.currentField
            if (field != null) {
                SetupStep(state, field, viewModel::onTextChange, viewModel::onNext, viewModel::onBack, viewModel::onSkip)
            } else {
                state.profile?.let { Summary(it, state.latestBodyweightKg, viewModel::startSetup) }
            }
        }
    }
}

private val MinHeightWithTitle = 220.dp
private val MinDrawingHeight = 88.dp

/** Of the whole screen: the keyboard doesn't change it. */
@Composable
private fun isOnItsSide(): Boolean = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }

/** The drawing stays where it is; only what is under it (or next to it, with the phone on its side) scrolls. */
@Composable
private fun SetupStep(
    state: BodyMeasurementsUiState, field: BodyField,
    onTextChange: (String) -> Unit, onNext: () -> Unit, onBack: () -> Unit, onSkip: () -> Unit
) {
    val scroll = rememberScrollState()
    val focusManager = LocalFocusManager.current
    // The keyboard only opens with a tap on the field, so every step starts with a big drawing.
    LaunchedEffect(field) {
        focusManager.clearFocus()
        scroll.scrollTo(0)
    }
    val hasDrawing = tapePlaceOf(field) != null
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val drawingHeight = minOf((maxWidth - 40.dp) * 0.72f, maxHeight * 0.42f).coerceAtLeast(MinDrawingHeight)
        if (isOnItsSide()) Row(Modifier.fillMaxSize()) {
            if (hasDrawing) TapeDrawing(field, Modifier.weight(1f).fillMaxHeight().padding(start = 20.dp, top = 4.dp, bottom = 8.dp))
            StepFields(state, field, scroll, onTextChange, onNext, onBack, onSkip, Modifier.weight(1f).fillMaxHeight())
        } else Column(Modifier.fillMaxSize()) {
            if (hasDrawing) TapeDrawing(field, Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp).height(drawingHeight))
            StepFields(state, field, scroll, onTextChange, onNext, onBack, onSkip, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun StepFields(
    state: BodyMeasurementsUiState, field: BodyField, scroll: ScrollState,
    onTextChange: (String) -> Unit, onNext: () -> Unit, onBack: () -> Unit, onSkip: () -> Unit, modifier: Modifier
) {
    val colors = LocalManga.current
    val steps = state.steps.orEmpty()
    val isLast = state.stepIndex == steps.lastIndex
    Column(
        modifier = modifier
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Step ${state.stepIndex + 1} of ${steps.size}", style = ZudonType.Small, color = colors.muted)
            if (steps.isNotEmpty()) ProgressBar((state.stepIndex + 1f) / steps.size, Modifier.fillMaxWidth())
        }
        Text(
            if (field.required) field.label else "${field.label} (optional)",
            style = ZudonType.Title, color = colors.ink
        )
        Text(field.instruction(), style = ZudonType.Body, color = colors.ink)
        MangaTextField(
            value = state.texts[field].orEmpty(),
            onValueChange = onTextChange,
            modifier = Modifier.fillMaxWidth(),
            label = "${field.label} (${field.unit})",
            isError = state.error != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = if (isLast) ImeAction.Done else ImeAction.Next
            ),
            keyboardActions = KeyboardActions(onAny = { onNext() }),
            textStyle = ZudonType.MovingNumber
        )
        state.error?.let { Text("! $it", style = ZudonType.Small, color = colors.redText) }
        state.armNote?.let { Text(it, style = ZudonType.Body, color = colors.ink) }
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
        Text("Measured $date", style = ZudonType.Small, color = LocalManga.current.muted)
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
            ValueRow("Bodyweight (latest log)", bodyweightKg?.let { WeightFormatter.format(it) } ?: "—", valueStyle = ZudonType.Number)
        }
        ArmCheck.noteFor(profile)?.let { Text(it, style = ZudonType.Body, color = LocalManga.current.ink) }
        Text(
            "These set the lift distance for your work numbers. Anything you skip uses an estimate from your height.",
            style = ZudonType.Small, color = LocalManga.current.muted
        )
        MangaButton("Measure again", onMeasureAgain, Modifier.fillMaxWidth())
    }
}

@Composable
private fun MeasurementRow(label: String, valueCm: Double?) {
    ValueRow(label, valueCm?.let { "${formatCm(it)} cm" } ?: "—", valueStyle = ZudonType.Number)
    RowLine()
}

internal fun formatCm(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(Locale.US, value)

@ScreenPreviews
@Preview(name = "On its side", widthDp = 740, heightDp = 340)
@Preview(name = "With the keyboard", widthDp = 360, heightDp = 400)
@Preview(name = "On its side with the keyboard", widthDp = 740, heightDp = 140)
@Composable
private fun SetupStepPreview() = ZudonTheme {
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
private fun BodySummaryPreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.paper)) {
        ScreenHeader(title = "BODY MEASUREMENTS", onBack = {})
        Summary(BodyProfile(measuredAtMs = 1_700_000_000_000, heightCm = 180.0, kneeHeightCm = 51.5), bodyweightKg = 102.5) {}
    }
}
