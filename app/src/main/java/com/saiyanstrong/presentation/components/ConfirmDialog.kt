package com.saiyanstrong.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** A question before something happens. Deleting is never a red button: Cancel is the solid one. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalManga.current
    val label = confirmLabel.sentenceCase()
    val destructive = label.startsWith("Delete") || label.startsWith("Remove") || label.startsWith("Discard")
    val confirm = { onConfirm(); onDismiss() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            // Room for the hard shadow inside the window.
            Modifier.fillMaxWidth().padding(end = 5.dp, bottom = 5.dp)
                .cutBox(title, colors.panel, colors.ink, 4.dp, shadow = 5.dp).padding(18.dp)
        ) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(if (title == title.uppercase()) title.sentenceCase() else title, style = SaiyanType.Title, color = colors.ink)
                Text(message, style = SaiyanType.Body, color = colors.ink, modifier = Modifier.padding(top = 8.dp))
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .cutBox("cancel", if (destructive) colors.ink else colors.panel, colors.ink)
                        .clickable(role = Role.Button, onClick = onDismiss).padding(8.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Cancel", style = SaiyanType.Heading, color = if (destructive) colors.onInk else colors.ink) }
                if (destructive) DeleteButton(label, confirm, Modifier.weight(1f))
                else SaiyanButton(confirm, Modifier.weight(1f)) { Text(label, textAlign = TextAlign.Center) }
            }
        }
    }
}

private fun String.sentenceCase() = lowercase().replaceFirstChar { it.uppercase() }

/** The box of an `AlertDialog`. Use it as the dialog's modifier, with a see-through `containerColor`. */
@Composable
fun Modifier.dialogBox(seed: String): Modifier = cutBox(seed, LocalManga.current.panel, LocalManga.current.ink, 4.dp)
