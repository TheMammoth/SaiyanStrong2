package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.TimeProblem
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

private const val MINUTE_MS = 60_000L

/** "18:32" */
fun clockText(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

/** The start or the end of a workout: hour and minutes to type, and what they mean. */
@Composable
fun WorkoutTimeDialog(
    title: String,
    savedMs: Long,
    /** The moment the user means with an hour and a minute. */
    pick: (hour: Int, minute: Int) -> Long,
    problem: (Long) -> TimeProblem?,
    /** How long the workout is with that time. */
    durationMs: (Long) -> Long,
    onSave: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalManga.current
    val minuteFocus = remember { FocusRequester() }
    var hour by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(clockText(savedMs).take(2))) }
    var minute by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(clockText(savedMs).takeLast(2))) }
    val hourNumber = hour.text.toIntOrNull()?.takeIf { it in 0..23 }
    val minuteNumber = minute.text.toIntOrNull()?.takeIf { it in 0..59 }
    val pickedMs = if (hourNumber != null && minuteNumber != null) pick(hourNumber, minuteNumber) else null
    val reason = pickedMs?.let(problem)
    fun step(minutes: Int) {
        val moved = clockText((pickedMs ?: return) + minutes * MINUTE_MS)
        hour = TextFieldValue(moved.take(2))
        minute = TextFieldValue(moved.takeLast(2))
    }
    MangaDialog(
        title, onDismiss,
        buttons = {
            SmallButton("Cancel", onDismiss, Modifier.weight(1f))
            SmallButton(
                "Save", { pickedMs?.let(onSave); onDismiss() }, Modifier.weight(1f), enabled = pickedMs != null && reason == null, solid = true
            )
        }
    ) {
        val focus = LocalFocusManager.current // the one of the dialog's own window
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SetCell(
                seed = "$title hour", value = hour, onValueChange = { hour = it.twoDigits() ?: hour }, hint = "hour",
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Next, onImeAction = { minuteFocus.requestFocus() },
                focusRequester = remember { FocusRequester() }, modifier = Modifier.weight(1f).semantics { contentDescription = "Hour" }
            )
            Text(":", style = ZudonType.Title, color = colors.ink)
            SetCell(
                seed = "$title minutes", value = minute, onValueChange = { minute = it.twoDigits() ?: minute }, hint = "min",
                keyboardType = KeyboardType.Number, imeAction = ImeAction.Done, onImeAction = { focus.clearFocus() },
                focusRequester = minuteFocus, modifier = Modifier.weight(1f).semantics { contentDescription = "Minutes" }
            )
        }
        val steps = listOf(-15, -5, 5, 15)
        steps.chunked(if (isBigText()) 2 else 4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CleanBoxes {
                    row.forEach { SmallButton(if (it < 0) "−${-it}" else "+$it", { focus.clearFocus(); step(it) }, Modifier.weight(1f), enabled = pickedMs != null) }
                }
            }
        }
        Text(
            if (pickedMs == null) "Type an hour from 0 to 23 and minutes from 0 to 59."
            else "${dayText(pickedMs)}, ${clockText(pickedMs)}." + if (reason == null) " Duration ${durationText(durationMs(pickedMs))}." else "",
            style = ZudonType.Body, color = colors.ink, modifier = Modifier.padding(top = 12.dp)
        )
        reason?.let { Text(it.text, style = ZudonType.Body, color = colors.redText) }
    }
}

/** null = not a number of one or two digits. */
private fun TextFieldValue.twoDigits(): TextFieldValue? = takeIf { text.length <= 2 && text.all(Char::isDigit) }

private fun dayText(ms: Long): String {
    val zone = ZoneId.systemDefault()
    return when (Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toEpochDay() - LocalDate.now(zone).toEpochDay()) {
        0L -> "Today"
        -1L -> "Yesterday"
        1L -> "Tomorrow"
        else -> SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(ms))
    }
}

/** "1 h 5 min" */
private fun durationText(ms: Long): String {
    val minutes = ms / MINUTE_MS
    return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f, widthDp = 320)
@Composable
private fun WorkoutTimePreview() = ZudonTheme {
    val now = System.currentTimeMillis()
    WorkoutTimeDialog("Start time", now, pick = { _, _ -> now }, problem = { null }, durationMs = { 65 * MINUTE_MS }, onSave = {}, onDismiss = {})
}
