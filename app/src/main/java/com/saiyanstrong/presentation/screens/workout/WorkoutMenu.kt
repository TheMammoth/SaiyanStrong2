package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.WorkoutDraft
import com.saiyanstrong.domain.util.WorkoutTimes
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.MangaIconButton
import com.saiyanstrong.presentation.components.MangaMenu
import com.saiyanstrong.presentation.components.MenuEntry
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.WorkoutTimeDialog
import com.saiyanstrong.presentation.components.clockText
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

private enum class WorkoutDialog { NAME, NOTE, START, THROW_AWAY }

/** The workout's name with its menu, and its note. [draft] = the workout as it is now. */
@Composable
internal fun WorkoutTitle(start: WorkoutStart, draft: () -> WorkoutDraft, actions: WorkoutActions) {
    val colors = LocalManga.current
    var isOpen by remember { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<WorkoutDialog?>(null) }
    val close = { dialog = null }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FitText(start.name, SaiyanType.Title, colors.ink, Modifier.weight(1f), maxLines = 2)
        Box {
            MangaIconButton(Icons.Default.MoreVert, "Workout options", { isOpen = true })
            MangaMenu("workout menu", isOpen, onDismiss = { isOpen = false }) {
                listOf(
                    MenuEntry("Name") { dialog = WorkoutDialog.NAME },
                    MenuEntry("Note") { dialog = WorkoutDialog.NOTE },
                    MenuEntry("Start time: ${clockText(start.startMs)}") { dialog = WorkoutDialog.START },
                    MenuEntry("Throw away", isDelete = true) { dialog = WorkoutDialog.THROW_AWAY }
                )
            }
        }
    }
    if (start.note.isNotEmpty()) Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Edit note") { dialog = WorkoutDialog.NOTE }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Default.Edit, contentDescription = "Note", tint = colors.ink, modifier = Modifier.size(18.dp))
        Text(start.note, style = SaiyanType.Small, color = colors.ink)
    }
    when (dialog) {
        WorkoutDialog.NAME -> TextDialog(
            "Name of the workout", "Leave it empty for \"${start.copy(title = "").name}\".", "Name", start.title,
            singleLine = true, onSave = actions::onRename, onDismiss = close
        )
        WorkoutDialog.NOTE -> TextDialog(
            "Note", "Only for this workout. You see it in History.", "Note", start.note,
            singleLine = false, onSave = actions::onSaveWorkoutNote, onDismiss = close
        )
        WorkoutDialog.START -> {
            val firstSetMs = remember { draft().firstSetMs }
            WorkoutTimeDialog(
                "Start time", start.startMs,
                pick = { hour, minute ->
                    val nowMs = System.currentTimeMillis()
                    WorkoutTimes.startAt(hour, minute, start.startMs, latestMs = minOf(firstSetMs ?: nowMs, nowMs))
                },
                problem = { WorkoutTimes.startProblem(it, firstSetMs, endMs = null, nowMs = System.currentTimeMillis()) },
                durationMs = { start.copy(pickedStartMs = it).durationMs(System.currentTimeMillis()) },
                onSave = actions::onPickStart, onDismiss = close
            )
        }
        WorkoutDialog.THROW_AWAY -> ThrowAwayDialog(remember { draft() }, onConfirm = actions::onThrowAway, onDismiss = close)
        null -> Unit
    }
}

@Composable
private fun TextDialog(title: String, hint: String, label: String, saved: String, singleLine: Boolean, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(saved) }
    MangaDialog(
        title, onDismiss,
        buttons = {
            SmallButton("Cancel", onDismiss, Modifier.weight(1f))
            SmallButton("Save", { onSave(text); onDismiss() }, Modifier.weight(1f), solid = true)
        }
    ) {
        Text(hint, style = SaiyanType.Small, color = LocalManga.current.muted, modifier = Modifier.padding(bottom = 10.dp))
        ArmorTextField(text, { text = it }, label, Modifier.fillMaxWidth(), singleLine = singleLine)
    }
}
