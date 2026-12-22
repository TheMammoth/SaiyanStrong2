package com.saiyanstrong.presentation.components

import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight

/** Destructive-action confirmation in the app's dark industrial style. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    // Destructive actions read red; anything else (Upgrade, Restore…) uses the action orange.
    val label = confirmLabel.lowercase().replaceFirstChar { it.uppercase() }
    val destructive = label.startsWith("Delete") || label.startsWith("Remove") || label.startsWith("Discard")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Armor,
        titleContentColor = TextHigh,
        textContentColor = TextMuted,
        title = { Text(title.uppercase(), style = SaiyanType.Title) },
        text = { Text(message, style = SaiyanType.Body) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(label, style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = if (destructive) Danger else GiOrange)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = SaiyanType.Body, color = TextHigh)
            }
        }
    )
}
