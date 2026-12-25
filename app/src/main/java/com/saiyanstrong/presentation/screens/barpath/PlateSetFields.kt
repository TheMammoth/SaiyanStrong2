package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.presentation.components.MangaTextField
import com.saiyanstrong.presentation.components.RpeBottomSheet
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SetTypeChips
import com.saiyanstrong.presentation.components.StyleChoiceRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** The real size of the biggest plate. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlateSizeFields(plateDiameterCm: String, plateCm: Double?, onPlateDiameterChanged: (String) -> Unit) {
    val colors = LocalManga.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Plate size", style = SaiyanType.Heading, color = colors.ink)
        Text(
            "Bumpers and 20/25 kg plates are 45 cm. Steel plates: 15 kg 40 cm, 10 kg 32.5 cm, 5 kg 23 cm.",
            style = SaiyanType.Small, color = colors.muted
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PLATE_PRESETS_CM.forEach { cm ->
                SaiyanChip("$cm cm", selected = plateCm == cm.toDouble(), onClick = { onPlateDiameterChanged(cm) })
            }
        }
        MangaTextField(
            plateDiameterCm, onPlateDiameterChanged, Modifier.fillMaxWidth(), label = "Other size (cm)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
}

/** Lift, weight and RPE of a video that has no set yet. RPE is only used by the Coach summary. */
@Composable
internal fun LiftFields(
    liftName: String?, weightKgInput: String, rpe: Float?,
    onChangeLift: () -> Unit, onWeightKgChanged: (String) -> Unit, onRpeChanged: (Float?) -> Unit,
) {
    var showRpeSheet by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Lift: ${liftName ?: "…"}", style = SaiyanType.Heading, color = LocalManga.current.ink, modifier = Modifier.weight(1f))
            SecondaryButton("Change", onChangeLift)
        }
        MangaTextField(
            weightKgInput, onWeightKgChanged, Modifier.fillMaxWidth(), label = "Weight lifted (kg)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        SaiyanChip(rpe?.let { "RPE ${formatRpe(it)}" } ?: "+ RPE (optional)", selected = rpe != null, onClick = { showRpeSheet = true })
    }
    if (showRpeSheet) {
        RpeBottomSheet(rpe, onSelect = { onRpeChanged(it); showRpeSheet = false }, onDismiss = { showRpeSheet = false })
    }
}

/** Set type, and the style of a video that has no set yet. */
@Composable
internal fun SetFields(
    setType: SetType, styles: List<LiftStyle>, styleChoice: Long, onSetTypeSelected: (SetType) -> Unit, onStyleSelected: (Long) -> Unit,
) {
    val colors = LocalManga.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Set type", style = SaiyanType.Heading, color = colors.ink)
        SetTypeChips(selected = setType, onSelect = onSetTypeSelected)
        if (styles.isNotEmpty()) {
            Text("Style", style = SaiyanType.Heading, color = colors.ink)
            StyleChoiceRow(styles, styleChoice, onStyleSelected)
        }
    }
}

/** Common plate diameters (cm): bumpers and 20/25 kg plates, then steel 15 / 10 / 5 kg. */
private val PLATE_PRESETS_CM = listOf("45", "40", "32.5", "23")

/** "8" / "8.5" — RPE as logged elsewhere in the app. */
private fun formatRpe(rpe: Float): String = if (rpe % 1f == 0f) rpe.toInt().toString() else rpe.toString()
