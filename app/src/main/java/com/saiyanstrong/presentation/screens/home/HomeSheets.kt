package com.saiyanstrong.presentation.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.BodyWeightLog
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.presentation.components.MangaSheet
import com.saiyanstrong.presentation.components.ProgressBar
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.StageDrawings
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.WeightFormatter

// ── Power Level info sheet ──────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PowerLevelInfoSheet(currentPower: Int, currentStage: SaiyanStage?, onDismiss: () -> Unit) {
    val colors = LocalManga.current
    MangaSheet("power level", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("WHAT IS POWER LEVEL?", style = SaiyanType.Title, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(
                "Every set you log adds to your Power Level. Heavier weight and more reps earn more, and " +
                    "heavy low-rep sets score a bigger multiplier than light high-rep ones. Cross a " +
                    "threshold below and you reach the next stage: your lifter gets a new drawing style.",
                style = SaiyanType.Body, color = colors.muted
            )
            Spacer(Modifier.height(12.dp))
            Text("You're at %,d.".format(currentPower), style = SaiyanType.Heading, color = colors.ink)
            Spacer(Modifier.height(18.dp))
            StageDrawings(current = currentStage)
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
    MangaSheet("bodyweight", onDismiss) {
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
                    textStyle = SaiyanType.MovingNumber.copy(color = TextHigh),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier
                        .weight(1f)
                        .cutBox("bodyweight field", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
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
    val colors = LocalManga.current
    val percent = (downloadState as? UpdateDownloadState.Downloading)?.percent
    Column(
        Modifier.fillMaxWidth().padding(bottom = SaiyanSpacing.Gap).cutBox("update", colors.panel, colors.ink)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val version = tagName.removePrefix("v")
            Text(
                if (percent == null) "Version $version is ready" else "Getting version $version, $percent%",
                style = SaiyanType.Body, color = colors.ink, modifier = Modifier.weight(1f).padding(vertical = 8.dp)
            )
            if (percent == null) {
                // Not red: the red button is the workout.
                Text(
                    "Update", style = SaiyanType.Heading, color = colors.onInk,
                    modifier = Modifier.cutBox("update now", colors.ink, colors.ink)
                        .clickable(role = Role.Button, onClick = onDownload).padding(horizontal = 16.dp, vertical = 13.dp)
                )
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = colors.ink) }
            }
        }
        if (percent != null) ProgressBar(percent / 100f, Modifier.fillMaxWidth().padding(end = 6.dp))
    }
}
