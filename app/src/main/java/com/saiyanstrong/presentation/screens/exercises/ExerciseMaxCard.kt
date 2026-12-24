package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.ui.graphics.Color
import com.saiyanstrong.presentation.components.dialogBox
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.usecase.ExerciseMax
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.presentation.screens.workout.fmtKg
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.WeightFormatter

private const val MAX_KG = 1000.0

/** The max that % and RPE targets in templates use: automatic, or a weight typed by the user. */
@Composable
internal fun ExerciseMaxCard(max: ExerciseMax, onSetFixedMax: (Double?) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    ArmorCard("max") {
        Text("Max for %", style = SaiyanType.Heading, color = TextHigh)
        Text(max.kg?.let(WeightFormatter::format) ?: "No max yet", style = SaiyanType.Number, color = LocalSaiyanAccent.current)
        Text(
            when {
                max.fixedKg != null -> "The weight you typed. Templates use it for % and RPE targets."
                max.autoKg != null -> "Your best estimated 1RM of the last 90 days. Templates use it for % and RPE targets."
                else -> "Log a set of 1 to 10 reps, or type your max. Templates use it for % and RPE targets."
            },
            style = SaiyanType.Small, color = TextMuted
        )
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SaiyanChip("Auto", max.fixedKg == null, { onSetFixedMax(null) })
            SaiyanChip("Fixed kg", max.fixedKg != null, { showDialog = true })
        }
    }
    if (showDialog) {
        var text by remember { mutableStateOf((max.fixedKg ?: max.autoKg)?.fmtKg()?.replace(',', '.').orEmpty()) }
        val typedKg = text.toNumberOrNull()?.takeIf { it > 0 && it <= MAX_KG }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            modifier = Modifier.dialogBox("fixed max"), containerColor = Color.Transparent,
            title = { Text("Fixed max", style = SaiyanType.Title, color = TextHigh) },
            text = { ArmorTextField(text, { text = it }, "kg", Modifier.fillMaxWidth(), KeyboardType.Decimal) },
            confirmButton = {
                TextButton(enabled = typedKg != null, onClick = { onSetFixedMax(typedKg); showDialog = false }) {
                    Text("Save", style = SaiyanType.Body, color = if (typedKg != null) TextHigh else TextMuted)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel", style = SaiyanType.Body, color = TextMuted) }
            }
        )
    }
}
