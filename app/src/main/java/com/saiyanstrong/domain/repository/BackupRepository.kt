package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.BackupInfo
import kotlinx.coroutines.flow.Flow

interface BackupRepository {
    val lastBackupInfo: Flow<BackupInfo?>

    suspend fun backupNow(): Result<Unit>
    suspend fun restoreLatest(): Result<Unit>

    /** Fire-and-forget: enqueues a background auto-backup, no-op when signed out. */
    fun scheduleAutoBackup()

    /** Takes back a planned auto-backup and stops one that is running. */
    suspend fun cancelAutoBackup()

    /** There is no backup in the cloud any more. */
    suspend fun forgetLastBackup()
}
