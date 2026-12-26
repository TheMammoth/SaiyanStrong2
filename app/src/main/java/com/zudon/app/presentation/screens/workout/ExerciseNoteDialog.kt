package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.ArmorTextField
import com.zudon.app.presentation.components.MangaDialog
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.SaiyanType

/** The user's own note on an exercise; saving it empty clears it. */
@Composable
internal fun ExerciseNoteDialog(exerciseName: String, note: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(note) }
    MangaDialog(
        exerciseName, onDismiss,
        buttons = {
            SmallButton("Cancel", onDismiss, Modifier.weight(1f))
            SmallButton("Save", { onSave(text); onDismiss() }, Modifier.weight(1f), solid = true)
        }
    ) {
        Text(
            "Shows every time you do this exercise. Leave it empty to clear it.", style = SaiyanType.Small, color = LocalManga.current.muted,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        ArmorTextField(text, { text = it }, "Note", Modifier.fillMaxWidth(), singleLine = false)
    }
}
