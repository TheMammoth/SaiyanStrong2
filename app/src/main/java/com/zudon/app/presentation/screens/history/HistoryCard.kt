package com.zudon.app.presentation.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkoutSession
import com.zudon.app.domain.util.videosText
import com.zudon.app.domain.util.automaticName
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.CardPicture
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val MAX_EXERCISE_LINES = 4
private val PictureWidth = 116.dp
private val PictureHeight = 150.dp
private val StripHeight = 110.dp

private val WorkoutSession.shownName: String get() = title.ifBlank { automaticName(dateMs) }

/** Swipe to the left to delete; it asks first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeableHistoryCard(item: HistoryItem.SessionCard, onClick: () -> Unit, onDelete: () -> Unit) {
    val session = item.session
    var showConfirm by remember { mutableStateOf(false) }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) showConfirm = true
            false  // never auto-dismiss: the dialog decides
        },
        positionalThreshold = { it * 0.4f }
    )
    if (showConfirm) {
        ConfirmDialog(
            title = "Delete session?",
            message = "\"${session.shownName}\" with ${session.exerciseLogs.sumOf { it.sets.size }} sets will be permanently deleted." +
                videosText(item.videoCount, item.toAnalyse)?.let { " Also $it." }.orEmpty(),
            onConfirm = onDelete,
            onDismiss = { showConfirm = false }
        )
    }
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val colors = LocalManga.current
            Box(
                Modifier.fillMaxSize().cutBox("session ${session.id}", colors.ink, colors.ink).padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) { Text("Delete", style = ZudonType.Heading, color = colors.onInk) }
        },
        enableDismissFromStartToEnd = false
    ) { HistoryCard(item, onClick) }
}

/** One workout: its lift, red with a PR, next to the name and the numbers; the exercises under them over the full width. */
@Composable
internal fun HistoryCard(item: HistoryItem.SessionCard, onClick: () -> Unit) {
    val colors = LocalManga.current
    val session = item.session
    val isPr = item.prCount > 0
    Column(Modifier.fillMaxWidth().cutBox("session ${session.id}", colors.panel, colors.ink, clip = true).clickable(onClick = onClick)) {
        if (isBigText()) {
            CardPicture(item.art, isPr, width = 360.dp, height = StripHeight, Modifier.fillMaxWidth().height(StripHeight))
            HistoryWords(item, Modifier.fillMaxWidth().padding(14.dp))
        } else Box(Modifier.fillMaxWidth()) {
            // The words decide the height; the picture only fills it.
            Box(Modifier.matchParentSize()) {
                CardPicture(item.art, isPr, PictureWidth, PictureHeight, Modifier.width(PictureWidth).fillMaxHeight().slantedEdge())
            }
            HistoryWords(item, Modifier.fillMaxWidth().heightIn(min = 124.dp).padding(start = PictureWidth + 8.dp, end = 14.dp, top = 12.dp, bottom = 12.dp))
        }
        ExerciseLines(session)
    }
}

/** The right side of the picture is cut at a slant, with an ink line. */
@Composable
private fun Modifier.slantedEdge(): Modifier {
    val colors = LocalManga.current
    return drawWithCache {
        val slant = 14.dp.toPx()
        val line = 3.dp.toPx()
        val rest = Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width - slant, size.height); close() }
        onDrawWithContent {
            drawContent()
            drawPath(rest, colors.panel)
            drawLine(colors.ink, Offset(size.width - line / 2, 0f), Offset(size.width - slant - line / 2, size.height), line)
        }
    }
}

@Composable
private fun HistoryWords(item: HistoryItem.SessionCard, modifier: Modifier) {
    val colors = LocalManga.current
    val session = item.session
    val date = remember(session.dateMs) { relativeSessionDate(session.dateMs, System.currentTimeMillis()) }
    Column(modifier) {
        Text("Chapter ${item.chapter}", style = ZudonType.Small, color = colors.muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(session.shownName, style = ZudonType.Title, color = colors.ink, modifier = Modifier.weight(1f, fill = false))
            if (item.hasVideo && item.toAnalyse == 0) {
                Icon(Icons.Default.Videocam, contentDescription = "Has a video analysis", tint = colors.ink, modifier = Modifier.padding(start = 8.dp).size(20.dp))
            }
        }
        if (item.toAnalyse > 0) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Videocam, contentDescription = null, tint = colors.ink, modifier = Modifier.padding(end = 6.dp).size(20.dp))
            Text("${item.toAnalyse} to analyse", style = ZudonType.Small, color = colors.ink)
        }
        item.programDay?.let { Text(it, style = ZudonType.Small, color = colors.ink) }
        Text(date, style = ZudonType.Small, color = colors.muted)
        Text("${formatDuration(session.durationMs)}, ${WeightFormatter.formatVolume(session.totalVolumeKg)}", style = ZudonType.Small, color = colors.muted)
        if (session.notes.isNotBlank()) {
            Text(
                session.notes.lineSequence().first { it.isNotBlank() }, style = ZudonType.Small, color = colors.ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (item.prCount > 0) {
            Text(
                if (item.prCount == 1) "1 PR" else "${item.prCount} PRs", style = ZudonType.Small, color = colors.onRed,
                modifier = Modifier.padding(top = 6.dp).cutBox("pr ${session.id}", colors.red, colors.ink, 2.dp, ink = BoxInk.CLEAN).padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

/** Up to 4 exercises: "3 × Deadlift (Barbell)" and the best set. */
@Composable
private fun ExerciseLines(session: WorkoutSession) {
    val lines = remember(session) { session.exerciseLogs.mapNotNull { log -> bestOf(log.sets)?.let { Triple(log.sets.size, log.exercise.name, it) } } }
    if (lines.isEmpty()) return
    val colors = LocalManga.current
    Spacer(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.take(MAX_EXERCISE_LINES).forEach { (sets, name, best) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("$sets × $name", style = ZudonType.Body, color = colors.ink, modifier = Modifier.weight(1f))
                Text(
                    "${WeightFormatter.format(best.weightKg)} × ${best.reps}" + if (best.isFailure) " F" else "",
                    style = ZudonType.Body.copy(fontFeatureSettings = "tnum"), color = if (best.isFailure) colors.redText else colors.muted
                )
            }
        }
        if (session.exerciseLogs.size > MAX_EXERCISE_LINES) {
            Text("+${session.exerciseLogs.size - MAX_EXERCISE_LINES} more", style = ZudonType.Small, color = colors.muted)
        }
    }
}

private fun bestOf(sets: List<SetLog>): SetLog? = sets.maxByOrNull { if (it.reps == 1) it.weightKg else it.weightKg * (1.0 + it.reps / 30.0) }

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

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "${s / 3600}h ${(s % 3600) / 60}m" else "${s / 60}m"
}
