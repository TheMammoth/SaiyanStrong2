package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.DuoCandidate
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Compare with…": two reps of this set, or another saved analysis of the same lift (newest first:
 * weight, date, average speed). Other analyses need this one saved first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuoPickerSheet(
    repCount: Int,
    defaultRep: Int,
    candidates: List<DuoCandidate>,
    canCompareOthers: Boolean,
    onCompareReps: (repA: Int, repB: Int) -> Unit,
    onCompareAnalysis: (analysisId: Long, repA: Int) -> Unit,
    onDismiss: () -> Unit,
) = MangaSheet("compare with", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    DuoPicker(repCount, defaultRep, candidates, canCompareOthers, onCompareReps, onCompareAnalysis)
}

/** One list, so everything can be reached on a small screen and with big text. */
@Composable
private fun DuoPicker(
    repCount: Int,
    defaultRep: Int,
    candidates: List<DuoCandidate>,
    canCompareOthers: Boolean,
    onCompareReps: (repA: Int, repB: Int) -> Unit,
    onCompareAnalysis: (analysisId: Long, repA: Int) -> Unit,
) {
    var repA by rememberSaveable { mutableIntStateOf(defaultRep.coerceIn(0, (repCount - 1).coerceAtLeast(0))) }
    var repB by rememberSaveable { mutableIntStateOf(if (repCount > 1) (if (repA == repCount - 1) 0 else repCount - 1) else 0) }
    val date = remember { SimpleDateFormat("d MMM yyyy", Locale.US) }
    val colors = LocalManga.current
    LazyColumn(
        Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Compare with…", style = ZudonType.Title, color = colors.ink) }
        item { RepChoice("Rep from this video (A)", repCount, repA) { repA = it } }
        if (repCount > 1) {
            item { RepChoice("Same set, compare with rep (B)", repCount, repB) { repB = it } }
            item {
                MangaButton(
                    "Compare rep ${repA + 1} with rep ${repB + 1}", { onCompareReps(repA, repB) }, Modifier.fillMaxWidth(),
                    enabled = repA != repB, seed = "compare reps"
                )
            }
        }
        item { Text("Other sets of this lift", style = ZudonType.Heading, color = colors.ink) }
        when {
            !canCompareOthers -> item { Text("Save first to compare with other sets.", style = ZudonType.Body, color = colors.ink) }
            candidates.isEmpty() -> item { Text("No other saved analyses of this lift yet.", style = ZudonType.Body, color = colors.ink) }
            else -> items(candidates, key = { it.id }) { candidate ->
                Row(
                    Modifier.fillMaxWidth().cutBox("analysis ${candidate.id}", colors.panel, colors.ink, 2.dp, ink = BoxInk.CLEAN)
                        .clickable(role = Role.Button) { onCompareAnalysis(candidate.id, repA) }
                        .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(candidate.massKg?.takeIf { it > 0 }?.let { WeightFormatter.format(it) } ?: "—", style = ZudonType.Heading, color = colors.ink)
                        Text(date.format(Date(candidate.createdAtMs)), style = ZudonType.Small, color = colors.muted)
                    }
                    Text(candidate.meanVelocityMs?.let { "${formatSpeed(it)} m/s" } ?: "—", style = ZudonType.Heading, color = colors.ink)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepChoice(title: String, count: Int, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Text(title, style = ZudonType.Body, color = LocalManga.current.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(count) { i -> ZudonChip("Rep ${i + 1}", i == selected, { onSelect(i) }, Modifier.minimumInteractiveComponentSize()) }
        }
    }
}

@Preview(name = "Compare with", widthDp = 360)
@Preview(name = "Small phone, big text", widthDp = 320, fontScale = 1.5f)
@Composable
private fun DuoPickerPreview() = ZudonTheme {
    AlwaysNight {
        Column(Modifier.background(LocalManga.current.paper).padding(top = 16.dp)) {
            DuoPicker(
                4, 1, listOf(DuoCandidate(id = 1, createdAtMs = 1_700_000_000_000, massKg = 250.0, meanVelocityMs = 0.27)), true, { _, _ -> }, { _, _ -> }
            )
        }
    }
}
