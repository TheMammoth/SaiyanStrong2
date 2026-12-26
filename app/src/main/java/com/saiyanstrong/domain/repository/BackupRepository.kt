package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.BackupOutcome
import com.saiyanstrong.domain.model.CloudBackup
import kotlinx.coroutines.flow.Flow

interface BackupRepository {
    /** The backup of the account that is signed in, as far as the app knows. */
    val cloudBackup: Flow<CloudBackup>

    /** Asks the server. An error gives [CloudBackup.Unknown], never [CloudBackup.None]. */
    suspend fun lookInCloud(): CloudBackup

    /**
     * Looks in the cloud first and never replaces a backup of another install, except the one made at
     * [replaceMadeAtMs]: the user saw its date and said yes.
     */
    suspend fun backupNow(replaceMadeAtMs: Long? = null): Result<BackupOutcome>
    suspend fun restoreLatest(): Result<Unit>

    /** Fire-and-forget: enqueues a background auto-backup, no-op when signed out. */
    fun scheduleAutoBackup()

    /** Takes back a planned auto-backup and stops one that is running. */
    suspend fun cancelAutoBackup()

    /** There is no backup in the cloud any more. */
    suspend fun forgetLastBackup()
}
