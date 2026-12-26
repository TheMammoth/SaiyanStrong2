package com.saiyanstrong.presentation.screens.settings

import androidx.compose.runtime.Composable
import com.saiyanstrong.domain.model.CloudBackup
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.RowLine

/** "Back up now" and "Restore from backup". What they say comes from the cloud, not from what this install remembers. */
@Composable
internal fun BackupLines(
    cloudBackup: CloudBackup, isBackingUp: Boolean, onBackUp: () -> Unit, isRestoring: Boolean, onRestore: () -> Unit,
    onLookAgain: () -> Unit, isDeleting: Boolean,
) {
    ActionRow(if (isBackingUp) "Backing up…" else "Back up now", onBackUp, enabled = !isBackingUp && !isRestoring && !isDeleting)
    RowLine()
    ActionRow(
        if (isRestoring) "Restoring…" else "Restore from backup", onRestore, hint = cloudBackup.hint(),
        enabled = !isRestoring && !isBackingUp && !isDeleting && cloudBackup is CloudBackup.Found
    )
    if (cloudBackup == CloudBackup.Unknown) {
        RowLine()
        ActionRow("Look for a backup again", onLookAgain)
    }
}

/** "Back up now" found the backup of another install. */
@Composable
internal fun ReplaceBackupDialog(found: CloudBackup.Found, onReplace: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    title = "Replace the backup?",
    message = "The backup in the cloud is from ${found.dateText()} and wasn't made by this install. Backing up now replaces it for good.",
    confirmLabel = "Replace it",
    onConfirm = onReplace,
    onDismiss = onDismiss,
    dismissLabel = "Keep it"
)
