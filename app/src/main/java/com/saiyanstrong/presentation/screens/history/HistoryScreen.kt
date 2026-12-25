package com.saiyanstrong.presentation.screens.history

import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import java.util.Calendar
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.Videocam
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.KiGold
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.util.automaticName
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.TextMuted
import androidx.compose.ui.text.style.TextOverflow
import com.saiyanstrong.util.WeightFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    onSessionClick: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenRecaps: () -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryContent(
        items = uiState.items,
        onSessionClick = onSessionClick,
        onDeleteSession = viewModel::deleteSession,
        onBack = onBack,
        onOpenRecaps = onOpenRecaps
    )
}

@Composable
internal fun HistoryContent(
    items: List<HistoryItem>,
    onSessionClick: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenRecaps: () -> Unit = {}
) {
    // History is a tab, so it has no back arrow ([onBack] is kept for callers).
    Scaffold(containerColor = Void) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScreenHeader(title = "History", actions = {
                TextButton(onClick = onOpenRecaps) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = LocalSaiyanAccent.current, modifier = Modifier.size(18.dp))
                    Text("Recaps", style = SaiyanType.Body, color = LocalSaiyanAccent.current, modifier = Modifier.padding(start = 6.dp))
                }
            })

            if (items.isEmpty()) {
                ArmorCard("history", modifier = Modifier.padding(SaiyanSpacing.Screen)) {
                    Text("No workouts yet", style = SaiyanType.Heading, color = TextHigh)
                    Text("Finish your first workout and it shows up here.", style = SaiyanType.Small, color = TextMuted)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = SaiyanSpacing.Screen, end = SaiyanSpacing.Screen, bottom = SaiyanSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { item ->
                    when (item) {
                        is HistoryItem.MonthHeader -> "header_${item.label}"
                        is HistoryItem.SessionCard -> "session_${item.session.id}"
                    }
                }) { item ->
                    when (item) {
                        is HistoryItem.MonthHeader -> MonthHeaderRow(item)
                        is HistoryItem.SessionCard -> SwipeableSessionRow(
                            session = item.session,
                            prCount = item.prCount,
                            hasVideo = item.hasVideo,
                            programDay = item.programDay,
                            onClick = { onSessionClick(item.session.id) },
                            onDelete = { onDeleteSession(item.session.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthHeaderRow(header: HistoryItem.MonthHeader) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(header.label, style = SaiyanType.Heading, color = TextHigh)
        Text(
            (if (header.count == 1) "1 workout" else "${header.count} workouts") +
                " · " + WeightFormatter.formatVolume(header.volumeKg),
            style = SaiyanType.Small, color = TextMuted
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeableSessionRow(
    session: WorkoutSession,
    prCount: Int = 0,
    hasVideo: Boolean = false,
    programDay: String? = null,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var showConfirm by remember { mutableStateOf(false) }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) showConfirm = true
            false  // never auto-dismiss — the dialog decides
        },
        positionalThreshold = { it * 0.4f }
    )

    if (showConfirm) {
        ConfirmDialog(
            title = "Delete session?",
            message = "\"${session.title.ifBlank { automaticName(session.dateMs) }}\" with ${session.exerciseLogs.sumOf { it.sets.size }} sets will be permanently deleted.",
            onConfirm = onDelete,
            onDismiss = { showConfirm = false }
        )
    }
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .cutBox("session ${session.id}", LocalManga.current.ink, LocalManga.current.ink)
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text("Delete", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = LocalManga.current.onInk)
            }
        },
        enableDismissFromStartToEnd = false
    ) {
        SessionCard(session = session, prCount = prCount, hasVideo = hasVideo, programDay = programDay, onClick = onClick)
    }
}

@Composable
internal fun SessionCard(session: WorkoutSession, prCount: Int = 0, hasVideo: Boolean = false, programDay: String? = null, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .cutBox("session ${session.id}", LocalManga.current.panel, LocalManga.current.ink, clip = true)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        // Title (+ video icon) · relative date · duration / volume / PRs
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(session.title.ifBlank { automaticName(session.dateMs) }, style = SaiyanType.Heading, color = TextHigh, modifier = Modifier.weight(1f, fill = false))
            if (hasVideo) {
                Icon(Icons.Default.Videocam, contentDescription = "Has a video analysis", tint = LocalSaiyanAccent.current,
                    modifier = Modifier.padding(start = 8.dp).size(18.dp))
            }
        }
        if (programDay != null) Text(programDay, style = SaiyanType.Small, color = LocalSaiyanAccent.current)
        Text(relativeSessionDate(session.dateMs, System.currentTimeMillis()), style = SaiyanType.Small, color = TextMuted)
        if (session.notes.isNotBlank()) Text(
            session.notes.replace('\n', ' '), style = SaiyanType.Small, color = TextHigh, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FooterStat(Icons.Default.Schedule, formatDuration(session.durationMs))
            FooterStat(Icons.Default.FitnessCenter, WeightFormatter.formatVolume(session.totalVolumeKg))
            if (prCount > 0) FooterStat(Icons.Default.EmojiEvents, if (prCount == 1) "1 PR" else "$prCount PRs", tint = KiGold)
        }

        // Up to 4 exercises: "3 × Deadlift (Barbell)" | best set
        val logs = session.exerciseLogs
        if (logs.isNotEmpty()) {
            HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 10.dp))
            logs.take(MAX_EXERCISE_LINES).forEach { log ->
                val bestSet = log.sets.maxByOrNull { s -> if (s.reps == 1) s.weightKg else s.weightKg * (1.0 + s.reps / 30.0) }
                if (bestSet != null) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(
                            "${log.sets.size} × ${log.exercise.name}",
                            style = SaiyanType.Body, color = TextHigh,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.6f)
                        )
                        Text(
                            "${WeightFormatter.format(bestSet.weightKg)} × ${bestSet.reps}" + if (bestSet.isFailure) " F" else "",
                            style = SaiyanType.Body.copy(fontFeatureSettings = "tnum"),
                            color = if (bestSet.isFailure) Danger else TextMuted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.4f), textAlign = TextAlign.End
                        )
                    }
                }
            }
            if (logs.size > MAX_EXERCISE_LINES) {
                Text("+${logs.size - MAX_EXERCISE_LINES} more", style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

private const val MAX_EXERCISE_LINES = 4

/** "Today · 18:30", "Yesterday · 07:10", "Mon 15 Dec · 18:30" (year added when not this year). */
internal fun relativeSessionDate(dateMs: Long, nowMs: Long): String {
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(dateMs))
    val day = Calendar.getInstance().apply { timeInMillis = dateMs }
    val today = Calendar.getInstance().apply { timeInMillis = nowMs }
    fun dayIndex(c: Calendar) = c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR)
    val label = when (dayIndex(today) - dayIndex(day)) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> SimpleDateFormat(
            if (day.get(Calendar.YEAR) == today.get(Calendar.YEAR)) "EEE d MMM" else "EEE d MMM yyyy",
            Locale.getDefault()
        ).format(Date(dateMs))
    }
    return "$label · $time"
}

@Composable
private fun FooterStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color = TextMuted
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp))
    }
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "${s / 3600}h ${(s % 3600) / 60}m" else "${s / 60}m"
}

@Preview(showBackground = true)
@PreviewLightDark
@Composable
internal fun HistoryContentPreview() {
    SaiyanTheme {
        HistoryContent(
            items = listOf(
                HistoryItem.MonthHeader("June 2026", 3),
                HistoryItem.SessionCard(
                    WorkoutSession(1, System.currentTimeMillis(), 3_600_000, emptyList(), 4250.0, 612),
                    prCount = 2
                )
            ),
            onSessionClick = {},
            onDeleteSession = {},
            onBack = {}
        )
    }
}
