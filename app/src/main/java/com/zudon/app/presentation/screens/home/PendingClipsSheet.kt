package com.zudon.app.presentation.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.FilmedClip
import com.zudon.app.domain.model.PendingClip
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.util.ClipRules
import com.zudon.app.domain.util.oldClipsQuestion
import com.zudon.app.domain.util.toAnalyseText
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.DeleteButton
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.screens.history.relativeSessionDate
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.SizeFormatter
import com.zudon.app.util.WeightFormatter

/** "3 videos to analyse, 420 MB" on Home; nothing when there are none. One video of a set opens at once, else the list. */
@Composable
internal fun PendingClipsLine(onOpenClip: (PendingClip) -> Unit, viewModel: PendingClipsViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    var isOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(rows.isEmpty()) { if (rows.isEmpty()) isOpen = false }
    if (rows.isEmpty()) return
    ClipsLine(rows) {
        // One without a set can only be deleted in the list, and there is the question about an old one.
        val only = rows.singleOrNull()?.takeIf { it.set != null && oldRows(rows).isEmpty() }
        if (only != null) onOpenClip(only.clip) else isOpen = true
    }
    if (isOpen) PendingClipsSheet(rows, onOpen = { isOpen = false; onOpenClip(it) }, onDelete = viewModel::onDelete, onKeep = viewModel::onKeep, onDismiss = { isOpen = false })
}

@Composable
private fun ClipsLine(rows: List<ClipRow>, onClick: () -> Unit) {
    val colors = LocalManga.current
    Row(
        Modifier.fillMaxWidth().padding(top = ZudonSpacing.Gap).heightIn(min = 48.dp).cutBox("videos to analyse", colors.panel, colors.ink, clip = true)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Videocam, contentDescription = null, tint = colors.ink, modifier = Modifier.size(24.dp))
        Text("${toAnalyseText(rows.size)}, ${sizeText(rows)}", style = ZudonType.Body, color = colors.ink, modifier = Modifier.weight(1f))
    }
}

private fun sizeText(rows: List<ClipRow>) = SizeFormatter.format(rows.sumOf { it.sizeBytes })

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingClipsSheet(
    rows: List<ClipRow>, onOpen: (PendingClip) -> Unit, onDelete: (List<PendingClip>) -> Unit, onKeep: (List<PendingClip>) -> Unit, onDismiss: () -> Unit
) = MangaSheet("videos to analyse", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) { ClipList(rows, onOpen, onDelete, onKeep) }

@Composable
private fun ClipList(
    rows: List<ClipRow>, onOpen: (PendingClip) -> Unit, onDelete: (List<PendingClip>) -> Unit, onKeep: (List<PendingClip>) -> Unit
) {
    val colors = LocalManga.current
    var deleting by remember { mutableStateOf<ClipRow?>(null) }
    deleting?.let { row ->
        ConfirmDialog(
            title = "Delete this video?",
            message = if (row.set == null) "It isn't analysed yet." else "It isn't analysed yet. The set stays.",
            onConfirm = { onDelete(listOf(row.clip)) }, onDismiss = { deleting = null }
        )
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(toAnalyseText(rows.size), style = ZudonType.Title, color = colors.ink)
        Text("${sizeText(rows)} on this phone. Tap one to analyse it.", style = ZudonType.Small, color = colors.muted)
        oldRows(rows).takeIf { it.isNotEmpty() }?.let { old -> OldClips(old, onDelete, onKeep) }
        rows.forEach { row -> ClipBox(row, onOpen = { onOpen(row.clip) }, onDelete = { deleting = row }) }
    }
}

/** The ones the app has to ask about now. */
private fun oldRows(rows: List<ClipRow>): List<ClipRow> {
    val old = ClipRules.toAskAbout(rows.map { it.clip }, System.currentTimeMillis()).map { it.id }.toSet()
    return rows.filter { it.clip.id in old }
}

/** After 14 days. Nothing goes by itself. */
@Composable
private fun OldClips(old: List<ClipRow>, onDelete: (List<PendingClip>) -> Unit, onKeep: (List<PendingClip>) -> Unit) = MangaPanel("old videos") {
    val clips = old.map { it.clip }
    Text(oldClipsQuestion(old.size, sizeText(old)), style = ZudonType.Body, color = LocalManga.current.ink)
    SecondaryButton("Keep ${if (old.size == 1) "it" else "them"}", { onKeep(clips) }, Modifier.fillMaxWidth().padding(top = 10.dp), seed = "keep old videos")
    DeleteButton("Delete ${if (old.size == 1) "it" else "them"}", { onDelete(clips) }, Modifier.padding(top = 10.dp))
}

@Composable
private fun ClipBox(row: ClipRow, onOpen: () -> Unit, onDelete: () -> Unit) {
    val colors = LocalManga.current
    val date = remember(row.clip.clip.filmedMs) { relativeSessionDate(row.clip.clip.filmedMs, System.currentTimeMillis()) }
    Column(
        Modifier.fillMaxWidth().cutBox("clip ${row.clip.id}", colors.panel, colors.ink, clip = true, ink = BoxInk.CLEAN)
            .clickable(onClickLabel = "Analyse", onClick = onOpen).padding(14.dp)
    ) {
        Text(row.exerciseName ?: "Exercise not known", style = ZudonType.Heading, color = colors.ink)
        Text(row.set?.let { "${WeightFormatter.format(it.weightKg)} × ${it.reps}" } ?: "Without a set", style = ZudonType.Body, color = colors.ink)
        Text("$date, ${SizeFormatter.format(row.sizeBytes)}", style = ZudonType.Small, color = colors.muted)
        DeleteButton("Delete", onDelete, Modifier.padding(top = 8.dp))
    }
}

private val previewRows = listOf(
    ClipRow(PendingClip(1, 1, 2, 0, FilmedClip("a", 1_700_000_000_000), Long.MAX_VALUE), "Deadlift (Barbell)", SetLog(1, 1, 180.0, 5), 48_000_000),
    ClipRow(PendingClip(2, null, 3, 0, FilmedClip("b", 1_699_000_000_000), 0), "Bench Press (Barbell)", null, 32_000_000)
)

@ScreenPreviews
@Composable
private fun ClipListPreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.paper)) {
        ClipsLine(previewRows) {}
        ClipList(previewRows, {}, {}, {})
    }
}
