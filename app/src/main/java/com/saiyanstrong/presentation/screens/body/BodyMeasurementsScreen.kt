package com.saiyanstrong.presentation.screens.body

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.ScouterGreen
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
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
            .background(Void)
            .imePadding()
    ) {
        ScreenHeader(title = "BODY MEASUREMENTS", onBack = goBack)
        if (!state.loaded) return@Column
        val field = state.currentField
        if (field != null) {
            SetupStep(state, field, viewModel)
        } else {
            state.profile?.let { Summary(it, state.latestBodyweightKg, viewModel::startSetup) }
        }
    }
}

@Composable
private fun SetupStep(state: BodyMeasurementsUiState, field: BodyField, viewModel: BodyMeasurementsViewModel) {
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
        Text("Step ${state.stepIndex + 1} of ${steps.size}", style = SaiyanType.Small, color = TextMuted)
        Text(
            if (field.required) field.label else "${field.label} (optional)",
            style = SaiyanType.Title, color = LocalSaiyanAccent.current
        )
        Text(field.instruction(), style = SaiyanType.Body, color = TextHigh)
        // Placeholder until the measuring videos exist.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(ArmorRaised, ArmorShapeSmall)
                .border(1.dp, Hairline, ArmorShapeSmall),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Straighten, contentDescription = null, tint = TextMuted)
                Spacer(Modifier.height(6.dp))
                Text("Video guide coming soon", style = SaiyanType.Small, color = TextMuted)
            }
        }
        OutlinedTextField(
            value = state.texts[field].orEmpty(),
            onValueChange = viewModel::onTextChange,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            singleLine = true,
            label = { Text("${field.label} (${field.unit})") },
            isError = state.error != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = if (isLast) ImeAction.Done else ImeAction.Next
            ),
            keyboardActions = KeyboardActions(onAny = { viewModel.onNext() }),
            textStyle = SaiyanType.MovingNumber,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LocalSaiyanAccent.current,
                unfocusedBorderColor = Hairline,
                focusedTextColor = TextHigh,
                unfocusedTextColor = TextHigh,
                focusedContainerColor = ArmorRaised,
                unfocusedContainerColor = ArmorRaised,
                focusedLabelColor = LocalSaiyanAccent.current,
                unfocusedLabelColor = TextMuted,
                cursorColor = LocalSaiyanAccent.current,
                errorBorderColor = Danger,
                errorLabelColor = Danger
            )
        )
        state.error?.let { Text(it, style = SaiyanType.Small, color = Danger) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.stepIndex > 0) {
                SecondaryButton(text = "Back", onClick = viewModel::onBack, modifier = Modifier.weight(1f))
            }
            SaiyanButton(onClick = viewModel::onNext, modifier = Modifier.weight(1f)) {
                Text(if (isLast) "Save" else "Next", style = SaiyanType.Heading)
            }
        }
        if (!field.required) {
            TextButton(onClick = viewModel::onSkip, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Skip this one", style = SaiyanType.Body, color = TextMuted)
            }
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
        Text("Measured $date", style = SaiyanType.Small, color = TextMuted)
        ArmorCard {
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
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bodyweight (latest log)", style = SaiyanType.Body, color = TextMuted)
                Text(bodyweightKg?.let { WeightFormatter.format(it) } ?: "—", style = SaiyanType.Number, color = ScouterGreen)
            }
        }
        Text(
            "These set the lift distance for your work numbers. Anything you skip uses an estimate from your height.",
            style = SaiyanType.Small, color = TextMuted
        )
        SaiyanButton(onClick = onMeasureAgain, modifier = Modifier.fillMaxWidth()) {
            Text("Measure again", style = SaiyanType.Heading)
        }
    }
}

@Composable
private fun MeasurementRow(label: String, valueCm: Double?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = SaiyanType.Body, color = TextMuted)
        Text(valueCm?.let { "${formatCm(it)} cm" } ?: "—", style = SaiyanType.Number, color = ScouterGreen)
    }
}

internal fun formatCm(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(Locale.US, value)
