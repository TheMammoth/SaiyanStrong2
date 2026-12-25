package com.saiyanstrong.presentation.screens.program

import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.MangaSlider
import com.saiyanstrong.presentation.components.SmallButton
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.saiyanstrong.presentation.components.cutBox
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.WeekChange
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.screens.workout.fmtKg
import com.saiyanstrong.presentation.theme.SaiyanType

/** Name, weeks and days per week, for a new program ([program] null) or an existing one. */
@Composable
internal fun ProgramSettingsDialog(program: Program?, onSave: (String, Int, Int) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(program?.name.orEmpty()) }
    var weeks by rememberSaveable { mutableIntStateOf(program?.weeks ?: 4) }
    var daysPerWeek by rememberSaveable { mutableIntStateOf(program?.daysPerWeek ?: 3) }
    // Two quick taps save once.
    var isSent by remember { mutableStateOf(false) }
    val losesPlannedDays = program?.days.orEmpty().any {
        (it.position.week > weeks || it.position.day > daysPerWeek) && it.template.exercises.isNotEmpty()
    }
    val save = {
        if (!isSent) {
            isSent = true
            onSave(name.trim(), weeks, daysPerWeek)
            onDismiss()
        }
    }
    MangaDialog(
        if (program == null) "New program" else "Edit program", onDismiss,
        buttons = {
            SmallButton("Cancel", onDismiss, Modifier.weight(1f))
            SmallButton(if (program == null) "Create" else "Save", save, Modifier.weight(1f), enabled = name.isNotBlank(), solid = true)
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ArmorTextField(name, { name = it }, "Program name", Modifier.fillMaxWidth())
            NumberPicker("Weeks", weeks, Program.MAX_WEEKS) { weeks = it }
            NumberPicker("Days per week", daysPerWeek, Program.MAX_DAYS_PER_WEEK) { daysPerWeek = it }
            if (losesPlannedDays) Warning("Days that no longer fit are deleted, with their exercises.")
        }
    }
}

/** From 1 to [max]: a slider for the long way, − and + for the exact number. */
@Composable
private fun NumberPicker(label: String, value: Int, max: Int, onChange: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    MangaSlider(label, (1..max).toList(), value, onChange)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallButton(
            "−", { onChange(value - 1) }, Modifier.weight(1f).semantics { contentDescription = "$label, one less" }, enabled = value > 1, seed = "$label less"
        )
        SmallButton(
            "+", { onChange(value + 1) }, Modifier.weight(1f).semantics { contentDescription = "$label, one more" }, enabled = value < max, seed = "$label more"
        )
    }
}

@Composable
private fun Warning(text: String) = Text("! $text", style = SaiyanType.Body, color = LocalManga.current.redText)

private val WeekChangeSaver = listSaver<WeekChange, Any>(
    save = { listOf(it.percentPoints, it.kg, it.rpe, it.sets) },
    restore = { WeekChange(it[0] as Double, it[1] as Double, it[2] as Float, it[3] as Int) }
)

/** "Copy week 1 to week 2", as it is or a bit heavier or lighter. */
@Composable
internal fun CopyWeekDialog(week: Int, replacesExercises: Boolean, onCopy: (WeekChange) -> Unit, onDismiss: () -> Unit) {
    var change by rememberSaveable(stateSaver = WeekChangeSaver) { mutableStateOf(WeekChange()) }
    MangaDialog(
        "Copy to week ${week + 1}", onDismiss,
        buttons = {
            SmallButton("Cancel", onDismiss, Modifier.weight(1f))
            SmallButton(if (replacesExercises) "Replace week ${week + 1}" else "Copy", { onCopy(change); onDismiss() }, Modifier.weight(1f), solid = true)
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Choose what changes. Leave it all at 0 for a plain copy. Warm-ups keep their load.",
                style = SaiyanType.Small, color = LocalManga.current.muted
            )
            ChangeRow("% of max", listOf(-10.0, -5.0, 0.0, 1.0, 2.5, 5.0), change.percentPoints, "%") { change = change.copy(percentPoints = it) }
            ChangeRow("Fixed kg", listOf(-10.0, -5.0, 0.0, 1.0, 2.5, 5.0), change.kg, " kg") { change = change.copy(kg = it) }
            ChangeRow("RPE", listOf(-1.0, -0.5, 0.0, 0.5, 1.0), change.rpe.toDouble(), "") { change = change.copy(rpe = it.toFloat()) }
            ChangeRow("Work sets per exercise", listOf(-1.0, 0.0, 1.0), change.sets.toDouble(), "") { change = change.copy(sets = it.toInt()) }
            if (replacesExercises) Warning("Week ${week + 1} already has exercises. They will be replaced.")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangeRow(label: String, options: List<Double>, selected: Double, unit: String, onSelect: (Double) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = SaiyanType.Body, color = LocalManga.current.ink)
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
