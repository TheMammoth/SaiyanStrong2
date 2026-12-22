package com.saiyanstrong.presentation.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.BodyWeightLog
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.accentFor
import com.saiyanstrong.util.WeightFormatter

// ── Power Level info sheet ──────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PowerLevelInfoSheet(currentPower: Int, currentStage: SaiyanStage?, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Armor) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("WHAT IS POWER LEVEL?", style = SaiyanType.Title, color = TextHigh)
            Spacer(Modifier.height(8.dp))
            Text(
                "Every set you log adds to your Power Level. Heavier weight and more reps earn more, and " +
                    "heavy low-rep sets score a bigger multiplier than light high-rep ones. Cross a " +
                    "threshold below and your Saiyan stage evolves, and the app's colour changes with it.",
                style = SaiyanType.Body, color = TextMuted
            )
            Spacer(Modifier.height(18.dp))
            Text("Stages", style = SaiyanType.Heading, color = TextHigh)
            Spacer(Modifier.height(6.dp))
            SaiyanStage.entries.forEach { stage ->
                val isCurrent = stage == currentStage
                val stageColor = accentFor(stage)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(ChipShape)
                        .background(if (isCurrent) stageColor.copy(alpha = 0.14f) else Color.Transparent)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(Modifier.size(10.dp)) { drawCircle(stageColor) }
                    Text(
                        stage.label + if (isCurrent) " (you)" else "",
                        style = SaiyanType.Body.copy(fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal),
                        color = if (isCurrent) stageColor else TextHigh,
                        modifier = Modifier.weight(1f)
                    )
                    Text("%,d".format(stage.threshold), style = SaiyanType.Small, color = TextMuted)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("You're at %,d.".format(currentPower), style = SaiyanType.Small, color = TextMuted)
        }
    }
}

// ── Bodyweight sheet ────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BodyWeightSheet(logs: List<BodyWeightLog>, onLog: (Double) -> Unit, onDismiss: () -> Unit) {
    val accent = LocalSaiyanAccent.current
    var input by remember { mutableStateOf("") }
    val latest = logs.firstOrNull()
    val previous = logs.getOrNull(1)
    fun save() {
        input.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }?.let { weightKg ->
            onLog(weightKg)
            input = ""
            onDismiss()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Armor) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("BODYWEIGHT", style = SaiyanType.Title, color = TextHigh)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(latest?.let { WeightFormatter.format(it.weightKg) } ?: "Not logged yet", style = SaiyanType.Number, color = TextHigh)
                if (latest != null && previous != null) {
                    val delta = latest.weightKg - previous.weightKg
                    Text(
                        "  ${if (delta >= 0) "+" else ""}${"%.1f".format(delta)} kg since last time",
                        style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
            if (logs.size >= 2) {
                Spacer(Modifier.height(12.dp))
                SparkLine(logs.take(15).reversed().map { it.weightKg }, accent, Modifier.fillMaxWidth().height(56.dp))
            }
            Spacer(Modifier.height(SaiyanSpacing.Section))
            Text("Log today's weight", style = SaiyanType.Heading, color = TextHigh)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    textStyle = SaiyanType.Number.copy(color = TextHigh),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier
                        .weight(1f)
                        .clip(ChipShape)
                        .background(ArmorRaised)
                        .border(1.dp, accent.copy(alpha = 0.5f), ChipShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
                Text("kg", style = SaiyanType.Body, color = TextMuted, modifier = Modifier.padding(horizontal = 12.dp))
            }
            Spacer(Modifier.height(SaiyanSpacing.Gap))
            SaiyanButton(onClick = { save() }, modifier = Modifier.fillMaxWidth(), enabled = input.isNotBlank()) {
                Text("Save", style = SaiyanType.Heading)
            }
        }
    }
}

// ── Update banner ────────────────────────────────────────────────────────────

@Composable
internal fun UpdateBanner(
    tagName: String,
    downloadState: UpdateDownloadState,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SaiyanSpacing.Screen, vertical = 4.dp)
            .clip(ChipShape)
            .background(GiOrange.copy(alpha = 0.14f))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = GiOrange, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("Update available", style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = TextHigh)
            Text(tagName, style = SaiyanType.Small, color = TextMuted)
        }
        when (downloadState) {
            is UpdateDownloadState.Downloading -> {
                Text("${downloadState.percent}%", style = SaiyanType.Small, color = GiOrange)
                CircularProgressIndicator(Modifier.size(20.dp).padding(end = 8.dp), color = GiOrange, strokeWidth = 2.dp)
            }
            else -> {
                TextButton(onClick = onDownload) { Text("Update", style = SaiyanType.Body, color = GiOrange) }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = TextMuted) }
            }
        }
    }
}

