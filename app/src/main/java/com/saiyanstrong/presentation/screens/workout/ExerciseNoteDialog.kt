package com.saiyanstrong.presentation.screens.workout

import androidx.compose.ui.graphics.Color
import com.saiyanstrong.presentation.components.dialogBox
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.components.ArmorTextField
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

/** The user's own note on an exercise; saving it empty clears it. */
@Composable
internal fun ExerciseNoteDialog(exerciseName: String, note: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogBox("exercise note"), containerColor = Color.Transparent,
        title = { Text(exerciseName, style = SaiyanType.Title, color = TextHigh) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Shows every time you do this exercise. Leave it empty to clear it.", style = SaiyanType.Small, color = TextMuted)
                ArmorTextField(text, { text = it }, "Note", Modifier.fillMaxWidth(), singleLine = false)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text); onDismiss() }) { Text("Save", style = SaiyanType.Body, color = TextHigh) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = SaiyanType.Body, color = TextMuted) }
        }
    )
}
