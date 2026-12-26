package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.CloudBackup

/** When a backup in the cloud may be replaced, and what the first bytes of its file say. */
object BackupRules {
    enum class Upload { YES, ASK, WAIT }

    /** Made when, by which version. */
    data class Header(val madeAtMs: Long, val appVersionCode: Int)

    /** [ownTimes] = the times of the backups this install uploaded or restored; 0 = none. */
    fun isOurs(madeAtMs: Long, ownTimes: Collection<Long>): Boolean = madeAtMs > 0L && madeAtMs in ownTimes

    /** [replaceMadeAtMs] = the backup the user said may be replaced. Another one in its place is asked about again. */
    fun upload(cloud: CloudBackup, replaceMadeAtMs: Long? = null): Upload = when (cloud) {
        CloudBackup.None -> Upload.YES
        is CloudBackup.Found -> if (cloud.isOurs || cloud.madeAtMs == replaceMadeAtMs) Upload.YES else Upload.ASK
        CloudBackup.Looking, CloudBackup.Unknown -> Upload.WAIT
    }

    /** [start] = the start of the file, or all of it. Null = it can't be read. */
    fun header(start: String): Header? {
        val (madeAt, version) = HEADER.find(start)?.destructured ?: return null
        return Header(madeAt.toLongOrNull() ?: return null, version.toIntOrNull() ?: return null)
    }

    private val HEADER = Regex("""^\s*\{\s*"timestampMs"\s*:\s*(\d+)\s*,\s*"appVersionCode"\s*:\s*(\d+)\s*,""")
}
