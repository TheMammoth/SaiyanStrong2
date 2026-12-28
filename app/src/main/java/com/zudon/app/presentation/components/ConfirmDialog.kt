package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnPage
import com.zudon.app.presentation.theme.ZudonType

/** A question before something happens. Deleting, or replacing what is there, is never a red button: Cancel is the solid one. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** "Keep it" when something of the user's would be gone. */
    dismissLabel: String = "Cancel"
) {
    val label = confirmLabel.sentenceCase()
    val destructive = listOf("Delete", "Remove", "Discard", "Throw", "Restore", "Replace", "Revoke").any { label.startsWith(it) }
    val confirm = { onConfirm(); onDismiss() }
    MangaDialog(
        if (title == title.uppercase()) title.sentenceCase() else title, onDismiss,
        buttons = {
            SmallButton(dismissLabel, onDismiss, Modifier.weight(1f), solid = destructive)
            if (destructive) DeleteButton(label, confirm, Modifier.weight(1f))
            else ZudonButton(confirm, Modifier.weight(1f)) { Text(label, textAlign = TextAlign.Center) }
        }
    ) { Text(message, style = ZudonType.Body, color = LocalManga.current.ink) }
}

/** A small window with a hard shadow. The content scrolls if it's too high, the buttons stay. */
@Composable
fun MangaDialog(title: String, onDismiss: () -> Unit, buttons: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) = OnPage {
    val colors = LocalManga.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            // Room for the ink and the hard shadow inside the window.
            Modifier.fillMaxWidth().padding(DialogRoom)
                .cutBox(title, colors.panel, colors.ink, 4.dp, shadow = 5.dp, inkRoom = DialogInk).padding(18.dp)
        ) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(title, style = ZudonType.Title, color = colors.ink, modifier = Modifier.padding(bottom = 8.dp))
                content()
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = buttons
            )
        }
    }
}

private fun String.sentenceCase() = lowercase().replaceFirstChar { it.uppercase() }

/** A window cuts off what is outside it, so the ink needs a little room in it. */
private val DialogRoom = PaddingValues(horizontal = 5.dp, vertical = 10.dp)
private val DialogInk = InkRoom(5.dp, 10.dp)

/** The box of an `AlertDialog`. Use it as the dialog's modifier, with a see-through `containerColor`. */
@Composable
fun Modifier.dialogBox(seed: String): Modifier =
    padding(DialogRoom).cutBox(seed, LocalManga.current.panel, LocalManga.current.ink, 4.dp, inkRoom = DialogInk)
