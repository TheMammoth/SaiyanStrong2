package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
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
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.toNumberOrNull
import com.saiyanstrong.presentation.screens.workout.fmtKg
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter

private const val MAX_KG = 1000.0

/** The max that % and RPE targets in templates use: automatic, or a weight typed by the user. */
@Composable
internal fun ExerciseMaxCard(max: ExerciseMax, onSetFixedMax: (Double?) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    ArmorCard("max") {
        Text("Max for %", style = SaiyanType.Title, color = LocalManga.current.ink)
        Text(max.kg?.let(WeightFormatter::format) ?: "No max yet", style = SaiyanType.Number, color = LocalManga.current.ink)
        Text(
            when {
                max.fixedKg != null -> "The weight you typed. Templates use it for % and RPE targets."
                max.autoKg != null -> "Your best estimated 1RM of the last 90 days. Templates use it for % and RPE targets."
                else -> "Log a set of 1 to 10 reps, or type your max. Templates use it for % and RPE targets."
            },
            style = SaiyanType.Small, color = LocalManga.current.muted
        )
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SaiyanChip("Auto", max.fixedKg == null, { onSetFixedMax(null) })
            SaiyanChip("Fixed kg", max.fixedKg != null, { showDialog = true })
        }
    }
    if (showDialog) {
        var text by remember { mutableStateOf((max.fixedKg ?: max.autoKg)?.fmtKg()?.replace(',', '.').orEmpty()) }
        val typedKg = text.toNumberOrNull()?.takeIf { it > 0 && it <= MAX_KG }
        MangaDialog("Fixed max", { showDialog = false }, buttons = {
            SmallButton("Cancel", { showDialog = false }, Modifier.weight(1f))
            SmallButton("Save", { onSetFixedMax(typedKg); showDialog = false }, Modifier.weight(1f), enabled = typedKg != null, solid = true)
        }) {
            ArmorTextField(text, { text = it }, "kg", Modifier.fillMaxWidth(), KeyboardType.Decimal)
        }
    }
}

@ScreenPreviews
@Composable
private fun ExerciseMaxPreview() = SaiyanTheme {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExerciseMaxCard(ExerciseMax(autoKg = 257.5, fixedKg = null)) {}
        ExerciseMaxCard(ExerciseMax(autoKg = null, fixedKg = null)) {}
    }
}
