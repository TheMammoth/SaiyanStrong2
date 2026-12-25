package com.saiyanstrong.presentation.screens.program

import androidx.compose.ui.graphics.Color
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.dialogBox
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.WeekChange
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.screens.workout.fmtKg
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

/** Name, weeks and days per week, for a new program ([program] null) or an existing one. */
@Composable
internal fun ProgramSettingsDialog(program: Program?, onSave: (String, Int, Int) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(program?.name.orEmpty()) }
    var weeks by remember { mutableIntStateOf(program?.weeks ?: 4) }
    var daysPerWeek by remember { mutableIntStateOf(program?.daysPerWeek ?: 3) }
    val losesPlannedDays = program?.days.orEmpty().any {
        (it.position.week > weeks || it.position.day > daysPerWeek) && it.template.exercises.isNotEmpty()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogBox("program dialog"), containerColor = Color.Transparent,
        title = { Text(if (program == null) "NEW PROGRAM" else "EDIT PROGRAM", style = SaiyanType.Title, color = TextHigh) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ArmorTextField(name, { name = it }, "Program name", Modifier.fillMaxWidth())
                NumberStepper("Weeks", weeks, 1..Program.MAX_WEEKS) { weeks = it }
                NumberStepper("Days per week", daysPerWeek, 1..Program.MAX_DAYS_PER_WEEK) { daysPerWeek = it }
                if (losesPlannedDays) {
                    Text("Days that no longer fit are deleted, with their exercises.", style = SaiyanType.Small, color = Danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), weeks, daysPerWeek); onDismiss() }, enabled = name.isNotBlank()) {
                Text(
                    if (program == null) "Create" else "Save", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold),
                    color = if (name.isNotBlank()) TextHigh else TextMuted
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = SaiyanType.Body, color = TextHigh) } }
    )
}

@Composable
private fun NumberStepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val accent = LocalSaiyanAccent.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = SaiyanType.Body, color = TextHigh, modifier = Modifier.weight(1f))
        TextButton(onClick = { onChange(value - 1) }, enabled = value > range.first) {
            Text("−", style = SaiyanType.Heading, color = if (value > range.first) accent else TextMuted)
        }
        Text("$value", style = SaiyanType.Heading, color = TextHigh, textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
        TextButton(onClick = { onChange(value + 1) }, enabled = value < range.last) {
            Text("+", style = SaiyanType.Heading, color = if (value < range.last) accent else TextMuted)
        }
    }
}

/** "Copy week 1 to week 2", as it is or a bit heavier or lighter. */
@Composable
internal fun CopyWeekDialog(week: Int, replacesExercises: Boolean, onCopy: (WeekChange) -> Unit, onDismiss: () -> Unit) {
    var change by remember { mutableStateOf(WeekChange()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogBox("program dialog"), containerColor = Color.Transparent,
        title = { Text("COPY TO WEEK ${week + 1}", style = SaiyanType.Title, color = TextHigh) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Choose what changes. Leave it all at 0 for a plain copy. Warm-ups keep their load.",
                    style = SaiyanType.Small, color = TextMuted
                )
                ChangeRow("% of max", listOf(-10.0, -5.0, 0.0, 1.0, 2.5, 5.0), change.percentPoints, "%") { change = change.copy(percentPoints = it) }
                ChangeRow("Fixed kg", listOf(-10.0, -5.0, 0.0, 1.0, 2.5, 5.0), change.kg, " kg") { change = change.copy(kg = it) }
                ChangeRow("RPE", listOf(-1.0, -0.5, 0.0, 0.5, 1.0), change.rpe.toDouble(), "") { change = change.copy(rpe = it.toFloat()) }
                ChangeRow("Work sets per exercise", listOf(-1.0, 0.0, 1.0), change.sets.toDouble(), "") { change = change.copy(sets = it.toInt()) }
                if (replacesExercises) {
                    Text("Week ${week + 1} already has exercises. They will be replaced.", style = SaiyanType.Small, color = Danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCopy(change); onDismiss() }) {
                Text(
                    if (replacesExercises) "Replace week ${week + 1}" else "Copy",
                    style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = if (replacesExercises) Danger else TextHigh
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = SaiyanType.Body, color = TextHigh) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangeRow(label: String, options: List<Double>, selected: Double, unit: String, onSelect: (Double) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = SaiyanType.Body, color = TextHigh)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                val sign = when {
                    option > 0 -> "+"
                    option < 0 -> "−"
                    else -> ""
                }
                SaiyanChip(sign + kotlin.math.abs(option).fmtKg() + unit, selected = option == selected, onClick = { onSelect(option) })
            }
        }
    }
}

/** Stays until the work is done and can't be closed. A short job never shows it. */
@Composable
internal fun WorkingDialog(text: String) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SHOW_WORKING_AFTER_MS)
        isVisible = true
    }
    if (isVisible) Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        val colors = LocalManga.current
        Row(
            Modifier.fillMaxWidth().cutBox("working", colors.panel, colors.ink, 4.dp).padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(color = colors.redText)
            Text(text, style = SaiyanType.Heading, color = colors.ink, modifier = Modifier.weight(1f))
        }
    }
}

private const val SHOW_WORKING_AFTER_MS = 200L
