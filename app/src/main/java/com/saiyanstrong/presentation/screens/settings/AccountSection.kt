package com.saiyanstrong.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.AuthUser
import com.saiyanstrong.domain.model.BackupInfo
import com.saiyanstrong.presentation.components.RowLine
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import java.text.DateFormat
import java.util.Date

/** Signing in, the backup and coach mode. [onRestore] only asks the question. */
@Composable
internal fun AccountSection(
    user: AuthUser?, isSigningIn: Boolean, onSignIn: () -> Unit, onSignOut: () -> Unit,
    backupInfo: BackupInfo?, isBackingUp: Boolean, onBackUp: () -> Unit, isRestoring: Boolean, onRestore: () -> Unit,
    coachStatus: CoachStatusUiState, onManageCoachMode: () -> Unit,
    isDeleting: Boolean, onDeleteAccount: () -> Unit, showsDelete: Boolean = ACCOUNT_DELETION_READY,
) {
    SectionHeader("Account")
    SettingsPanel("account") {
        if (user == null) {
            Column(Modifier.padding(horizontal = SettingsPadding, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Sign in to back up your training history to the cloud. The app works fully offline either way.",
                    style = SaiyanType.Body, color = LocalManga.current.ink
                )
                SmallButton(
                    if (isSigningIn) "Signing in…" else "Sign in with Google", onSignIn, Modifier.fillMaxWidth(),
                    enabled = !isSigningIn, solid = true, seed = "sign in"
                )
            }
            return@SettingsPanel
        }
        val lastBackup = backupInfo?.let {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it.lastBackupAtMs))
        } ?: "never"
        ValueRow(
            user.email ?: user.displayName ?: "Google account", null, hint = "Signed in. Last backup: $lastBackup", sidePadding = SettingsPadding
        )
        RowLine()
        ActionRow(if (isBackingUp) "Backing up…" else "Back up now", onBackUp, enabled = !isBackingUp && !isDeleting)
        RowLine()
        ActionRow(
            if (isRestoring) "Restoring…" else "Restore from backup", onRestore,
            hint = if (backupInfo == null) "There is no backup yet" else "Replaces what's on this phone",
            enabled = !isRestoring && !isDeleting && backupInfo != null
        )
        RowLine()
        CoachRow(coachStatus, onManageCoachMode)
        RowLine()
        ActionRow("Sign out", onSignOut, enabled = !isDeleting)
        if (showsDelete) {
            RowLine()
            DeleteAccountRow(isDeleting, enabled = !isBackingUp && !isRestoring, onDelete = onDeleteAccount)
        }
    }
}

@Composable
private fun CoachRow(status: CoachStatusUiState, onOpen: () -> Unit) {
    val expires = status.entitlementExpiresAtMs?.let { "Active until ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))}" }
    ActionRow(
        "Coach mode", onOpen,
        value = when {
            status.isLoading -> "Checking…"
            status.isCoach -> expires ?: "Active"
            else -> "Not a coach yet"
        },
        hint = if (status.isCoach) "Manage invites & linked athletes" else "Invite codes & linked coaches. You can enter a code from a coach here."
    )
}
