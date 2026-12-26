package com.saiyanstrong.domain.model

/** What the app knows about the backup in the cloud. */
sealed interface CloudBackup {
    /** The server is being asked. */
    data object Looking : CloudBackup

    /** No internet or an error: there may be one, so nothing is uploaded. */
    data object Unknown : CloudBackup

    /** Only when the server really said so. */
    data object None : CloudBackup

    data class Found(
        /** 0 = the start of the file can't be read. */
        val madeAtMs: Long,
        val appVersionCode: Int,
        /** This install uploaded or restored it, so its data is on this phone. */
        val isOurs: Boolean,
    ) : CloudBackup
}

/** How "Back up now" ended. */
sealed interface BackupOutcome {
    data object Done : BackupOutcome

    /** Nothing was uploaded: the backup in the cloud is from another install. */
    data class NotOurs(val found: CloudBackup.Found) : BackupOutcome
}
