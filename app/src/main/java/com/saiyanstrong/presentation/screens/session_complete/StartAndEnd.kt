package com.saiyanstrong.presentation.screens.session_complete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.util.WorkoutTimes
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.WorkoutTimeDialog
import com.saiyanstrong.presentation.components.clockText

private enum class EditedTime { START, END }

/** Start and end of a finished workout. A tap changes one of them, the other one stays. */
@Composable
internal fun StartAndEnd(session: WorkoutSession, onChange: (startMs: Long, endMs: Long) -> Unit) {
    var edited by rememberSaveable { mutableStateOf<EditedTime?>(null) }
    val startMs = session.dateMs
    val endMs = session.dateMs + session.durationMs
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallButton("Start ${clockText(startMs)}", { edited = EditedTime.START }, Modifier.weight(1f), seed = "start time")
        SmallButton("End ${clockText(endMs)}", { edited = EditedTime.END }, Modifier.weight(1f), seed = "end time")
    }
    val now = System::currentTimeMillis
    when (edited) {
        EditedTime.START -> {
            val firstSetMs = session.exerciseLogs.flatMap { it.sets }.minOfOrNull { it.timestampMs }
            WorkoutTimeDialog(
                "Start time", startMs,
                pick = { hour, minute -> WorkoutTimes.startAt(hour, minute, startMs, latestMs = minOf(firstSetMs ?: endMs, endMs)) },
                problem = { WorkoutTimes.startProblem(it, firstSetMs, endMs, now()) }, durationMs = { endMs - it },
                onSave = { onChange(it, endMs) }, onDismiss = { edited = null }
            )
        }
        EditedTime.END -> WorkoutTimeDialog(
            "End time", endMs, pick = { hour, minute -> WorkoutTimes.endAt(hour, minute, endMs, startMs, now()) },
            problem = { WorkoutTimes.endProblem(it, startMs, now()) }, durationMs = { it - startMs },
            onSave = { onChange(startMs, it) }, onDismiss = { edited = null }
        )
        null -> Unit
    }
}
