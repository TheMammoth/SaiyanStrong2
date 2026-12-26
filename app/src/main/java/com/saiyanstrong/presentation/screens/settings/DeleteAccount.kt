package com.saiyanstrong.presentation.screens.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.AccountDeletion
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.DeleteButton

/** Stays false until the server function is online and tested: docs/deploy_delete_account.md */
internal const val ACCOUNT_DELETION_READY = false

/** The button and its question. */
@Composable
internal fun DeleteAccountRow(isDeleting: Boolean, enabled: Boolean, onDelete: () -> Unit) {
    var asks by rememberSaveable { mutableStateOf(false) }
    DeleteButton(
        if (isDeleting) "Deleting…" else "Delete account and cloud data", { asks = true },
        Modifier.fillMaxWidth().padding(horizontal = SettingsPadding, vertical = 10.dp),
        enabled = enabled && !isDeleting, seed = "delete account"
    )
    if (asks) ConfirmDialog(
        title = "Delete your account?",
        message = "Your cloud backup, your profile and your coach links are deleted for good. The workouts and videos on this phone stay.",
        confirmLabel = "Delete account",
        onConfirm = onDelete,
        onDismiss = { asks = false },
        dismissLabel = "Keep it"
    )
}

internal fun AccountDeletion.message(): String = when (this) {
    AccountDeletion.DELETED -> "Your account and cloud data are deleted."
    AccountDeletion.SUBSCRIPTION_RUNNING -> "You have a running Coach subscription. Cancel it first, then delete your account."
    AccountDeletion.FAILED -> "This didn't work. Nothing on this phone was changed. Try again."
}
