package com.saiyanstrong.presentation.screens.settings

import com.saiyanstrong.domain.model.CloudBackup
import java.text.DateFormat
import java.util.Date

internal const val RESTORE_FAILED_TEXT = "Restore failed. Try again."

internal fun CloudBackup.Found.dateText(): String =
    if (madeAtMs == 0L) "an unknown date" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(madeAtMs))

/** The line under "Restore from backup". */
internal fun CloudBackup.hint(): String = when (this) {
    CloudBackup.Looking -> "Looking for a backup…"
    CloudBackup.Unknown -> "Couldn't look for a backup"
    CloudBackup.None -> "There is no backup yet"
    is CloudBackup.Found ->
        if (isOurs) "Backup from ${dateText()}. Replaces what's on this phone"
        else "There is a backup from another install (${dateText()}). Restore it or replace it."
}
