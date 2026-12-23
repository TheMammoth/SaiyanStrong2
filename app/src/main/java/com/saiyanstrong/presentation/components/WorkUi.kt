package com.saiyanstrong.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.WorkMissing
import com.saiyanstrong.domain.model.WorkResult
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.WorkFormatter

/** A set's work: "8.2 kJ", "≈ 8.2 kJ", or "— kJ" that says why when tapped. */
@Composable
fun SetWorkLabel(work: WorkResult, modifier: Modifier = Modifier) {
    val kj = work.kilojoules
    if (kj != null) {
        Text(
            WorkFormatter.format(kj, work.estimated), style = SaiyanType.Small, color = TextMuted, maxLines = 1,
            modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
        return
    }
    var showHint by remember { mutableStateOf(false) }
    Text(
        "— kJ", style = SaiyanType.Small, color = TextMuted, maxLines = 1,
        modifier = modifier.clip(ChipShape).clickable { showHint = true }.padding(horizontal = 8.dp, vertical = 4.dp)
    )
    if (showHint) {
        AlertDialog(
            onDismissRequest = { showHint = false },
            containerColor = Armor,
            titleContentColor = TextHigh,
            textContentColor = TextMuted,
            title = { Text("NO WORK VALUE", style = SaiyanType.Title) },
            text = { Text(missingWorkText(work.missing), style = SaiyanType.Body) },
            confirmButton = {
                TextButton(onClick = { showHint = false }) {
                    Text("OK", style = SaiyanType.Body, color = LocalSaiyanAccent.current)
                }
            }
        )
    }
}

private fun missingWorkText(missing: WorkMissing?): String = when (missing) {
    WorkMissing.NO_BODYWEIGHT -> "Part of your body moves in this lift. Log your bodyweight on the Home screen to see its work."
    WorkMissing.NOT_A_LIFT -> "Holds and carries don't lift a weight up, so they have no kJ. They still count as hard sets."
    WorkMissing.NO_ROM, null ->
        "The app doesn't know how far this weight moves. Add your height in Settings, Body measurements, " +
            "or measure this exercise on its About tab."
}

/** "2 sets not counted" under a total that leaves sets out, or null. */
fun missingSetsNote(missingSets: Int): String? = when (missingSets) {
    0 -> null
    1 -> "1 set not counted"
    else -> "$missingSets sets not counted"
}

/** Why work instead of tonnage: the squat vs calf raise example of docs/work_metric_spec.md. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhyKjSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Armor
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("WHY KJ?", style = SaiyanType.Title, color = TextHigh)
            Text(
                "Tonnage is weight × reps. It ignores how far the weight moves, so short lifts look huge.",
                style = SaiyanType.Body, color = TextHigh
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExampleRow("At 100 kg bodyweight", "Tonnage", "Work", header = true)
                ExampleRow("Squat 200 kg × 5", "1,000 kg", "8.2 kJ")
                ExampleRow("Calf raise 200 kg × 20", "4,000 kg", "5.2 kJ")
            }
            Text(
                "The calf raise has four times the tonnage, but the weight moves about 9 cm instead of 60. The squat is more work.",
                style = SaiyanType.Body, color = TextHigh
            )
            Text(
                "Work (kJ) = weight that moves × gravity × distance × reps. The part of your body that moves counts too. " +
                    "Only lifting counts, not lowering.",
                style = SaiyanType.Body, color = TextMuted
            )
            Text(
                "kWh is the same work in the unit on your electricity bill: 3,600 kJ = 1 kWh. A workout is often only 0.01 to 0.03 kWh.",
                style = SaiyanType.Body, color = TextMuted
            )
            Text(
                "≈ means estimated: the distance comes from your height or body lengths, or the exercise uses a cable or machine. " +
                    "Measure an exercise on its About tab for a better number.",
                style = SaiyanType.Body, color = TextMuted
            )
            Text(
                "Hard sets are sets at RPE 7 or higher. Without an RPE, every set except a warm-up counts.",
                style = SaiyanType.Body, color = TextMuted
            )
        }
    }
}

@Composable
private fun ExampleRow(label: String, tonnage: String, work: String, header: Boolean = false) {
    val style = if (header) SaiyanType.Small else SaiyanType.Body
    val color = if (header) TextMuted else TextHigh
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = style, color = color, modifier = Modifier.weight(1.8f))
        Text(tonnage, style = style, color = color, modifier = Modifier.weight(1f))
        Text(work, style = style, color = color, modifier = Modifier.weight(0.8f))
    }
}
