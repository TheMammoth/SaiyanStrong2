package com.saiyanstrong.presentation.screens.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SetTypeChips
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.presentation.screens.workout.fmtKg
import com.saiyanstrong.presentation.screens.workout.formatRestLabel
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

private val RPE_CHOICES = (12..20).map { it / 2f }
private const val DEFAULT_REST_SEC = 120

/** What the user typed for one set; [toTarget] is null while something is missing or out of range. */
internal data class SetTargetInput(
    val setType: SetType,
    val repsMin: String,
    val repsMax: String,
    val isAmrap: Boolean,
    val loadMode: TargetLoad,
    val kg: String,
    val percent: String,
    val rpe: Float,
    val restSec: Int?
) {
    fun toTarget(): TemplateSet? {
        val low = repsMin.trim().toIntOrNull()?.takeIf { it in 1..100 } ?: return null
        val high = if (isAmrap || repsMax.isBlank()) low else repsMax.trim().toIntOrNull()?.takeIf { it in low..100 } ?: return null
        val targetKg = if (loadMode == TargetLoad.KG) kg.toNumberOrNull()?.takeIf { it in 0.0..1000.0 } ?: return null else null
        val isPercent = loadMode == TargetLoad.PERCENT || loadMode == TargetLoad.TOP_SET_PERCENT
        val targetPercent = if (isPercent) percent.toNumberOrNull()?.takeIf { it in 1.0..150.0 } ?: return null else null
        return TemplateSet(setType, low, high, isAmrap, loadMode, targetKg, targetPercent, rpe.takeIf { loadMode == TargetLoad.RPE }, restSec)
    }

    companion object {
        fun of(set: TemplateSet) = SetTargetInput(
            set.setType, "${set.repsMin}", if (set.repsMax > set.repsMin) "${set.repsMax}" else "", set.isAmrap, set.loadMode,
            set.targetKg?.typed().orEmpty(), set.targetPercent?.typed().orEmpty(), set.targetRpe ?: 8f, set.restSec
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SetTargetSheet(
    initial: TemplateSet,
    exerciseName: String,
    /** Another set of this exercise is marked as top set. */
    hasOtherTopSet: Boolean,
    onSave: (TemplateSet) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf(SetTargetInput.of(initial)) }
    val target = input.toTarget()
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Armor
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(exerciseName, style = SaiyanType.Heading, color = TextHigh)
            SetTypeChips(input.setType, { input = input.copy(setType = it) })

            Label("Reps")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArmorTextField(input.repsMin, { input = input.copy(repsMin = it) }, "Reps", Modifier.weight(1f), KeyboardType.Number)
                if (!input.isAmrap) {
                    ArmorTextField(input.repsMax, { input = input.copy(repsMax = it) }, "To (optional)", Modifier.weight(1f), KeyboardType.Number)
                }
                SaiyanChip("Or more", input.isAmrap, { input = input.copy(isAmrap = !input.isAmrap) })
            }

            Label("Weight")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetLoad.entries.forEach { mode -> SaiyanChip(mode.label(), input.loadMode == mode, { input = input.copy(loadMode = mode) }) }
            }
            when (input.loadMode) {
                TargetLoad.NONE -> Hint("The row starts with last time's weight.")
                TargetLoad.KG -> ArmorTextField(input.kg, { input = input.copy(kg = it) }, "kg", Modifier.fillMaxWidth(), KeyboardType.Decimal)
                TargetLoad.PERCENT -> ArmorTextField(input.percent, { input = input.copy(percent = it) }, "% of max", Modifier.fillMaxWidth(), KeyboardType.Decimal)
                TargetLoad.TOP_SET_PERCENT -> {
                    ArmorTextField(input.percent, { input = input.copy(percent = it) }, "% of top set", Modifier.fillMaxWidth(), KeyboardType.Decimal)
                    if (!hasOtherTopSet) Hint("Mark another set of this exercise as Top set, so there is a weight to work from.")
                }
                TargetLoad.RPE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RPE_CHOICES.forEach { rpe -> SaiyanChip(rpe.toDouble().fmtKg(), input.rpe == rpe, { input = input.copy(rpe = rpe) }) }
                }
            }

            Label("Rest after this set")
            Row(verticalAlignment = Alignment.CenterVertically) {
                val rest = input.restSec
                TextButton(onClick = { input = input.copy(restSec = ((rest ?: DEFAULT_REST_SEC) - 15).coerceAtLeast(10)) }) {
                    Text("−15 s", style = SaiyanType.Body, color = GiOrange)
                }
                Text(rest?.let(::formatRestLabel) ?: "Default", style = SaiyanType.Body, color = TextHigh)
                TextButton(onClick = { input = input.copy(restSec = ((rest ?: DEFAULT_REST_SEC) + 15).coerceAtMost(600)) }) {
                    Text("+15 s", style = SaiyanType.Body, color = GiOrange)
                }
                if (rest != null) {
                    TextButton(onClick = { input = input.copy(restSec = null) }) { Text("Use default", style = SaiyanType.Body, color = TextMuted) }
                }
            }

            SaiyanButton(onClick = { target?.let(onSave) }, enabled = target != null, modifier = Modifier.fillMaxWidth()) {
                Text("Done", style = SaiyanType.Heading)
            }
            TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Delete set", style = SaiyanType.Body, color = Danger)
            }
        }
    }
}

/** As the user would type it, with every decimal: 100, 101.25. */
internal fun Double.typed(): String = if (this == toLong().toDouble()) "${toLong()}" else "$this"

private fun TargetLoad.label(): String = when (this) {
    TargetLoad.NONE -> "None"
    TargetLoad.KG -> "kg"
    TargetLoad.PERCENT -> "% of max"
    TargetLoad.RPE -> "RPE"
    TargetLoad.TOP_SET_PERCENT -> "% of top set"
}

@Composable
private fun Label(text: String) = Text(text, style = SaiyanType.Small, color = LocalSaiyanAccent.current)

@Composable
private fun Hint(text: String) = Text(text, style = SaiyanType.Small, color = TextMuted)
