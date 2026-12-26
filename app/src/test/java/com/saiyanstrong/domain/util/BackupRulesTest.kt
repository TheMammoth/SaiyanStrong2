package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.CloudBackup
import com.saiyanstrong.domain.util.BackupRules.Upload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRulesTest {
    private fun found(madeAtMs: Long, isOurs: Boolean) = CloudBackup.Found(madeAtMs, 198, isOurs)

    @Test
    fun `ours is only a backup with a time this install knows`() {
        assertTrue(BackupRules.isOurs(500L, listOf(500L, 0L)))
        assertTrue(BackupRules.isOurs(500L, listOf(300L, 500L)))
        assertFalse(BackupRules.isOurs(500L, listOf(499L, 501L)))
        assertFalse(BackupRules.isOurs(500L, listOf(0L, 0L)))
    }

    @Test
    fun `a new install without a backup and a file without a time don't match`() = assertFalse(BackupRules.isOurs(0L, listOf(0L, 0L)))

    @Test
    fun `uploads only over nothing or our own backup`() {
        assertEquals(Upload.YES, BackupRules.upload(CloudBackup.None))
        assertEquals(Upload.YES, BackupRules.upload(found(500L, isOurs = true)))
        assertEquals(Upload.ASK, BackupRules.upload(found(500L, isOurs = false)))
    }

    @Test
    fun `not known is never none`() {
        assertEquals(Upload.WAIT, BackupRules.upload(CloudBackup.Unknown))
        assertEquals(Upload.WAIT, BackupRules.upload(CloudBackup.Looking))
        assertEquals(Upload.WAIT, BackupRules.upload(CloudBackup.Unknown, replaceMadeAtMs = 500L))
    }

    @Test
    fun `a yes is only for the backup the user saw`() {
        assertEquals(Upload.YES, BackupRules.upload(found(500L, isOurs = false), replaceMadeAtMs = 500L))
        assertEquals(Upload.ASK, BackupRules.upload(found(600L, isOurs = false), replaceMadeAtMs = 500L))
    }

    @Test
    fun `reads time and version from the start of the file`() {
        val header = BackupRules.Header(1766700000000L, 198)
        assertEquals(header, BackupRules.header("""{"timestampMs":1766700000000,"appVersionCode":198,"payload":{"sess"""))
        assertEquals(header, BackupRules.header("""{ "timestampMs": 1766700000000, "appVersionCode": 198, "payload": {}}"""))
    }

    @Test
    fun `something else has no header`() {
        assertNull(BackupRules.header(""))
        assertNull(BackupRules.header("<html></html>"))
        assertNull(BackupRules.header("""{"payload":{"setLogs":[{"timestampMs":5}]}}"""))
        // Cut off in the middle of a number.
        assertNull(BackupRules.header("""{"timestampMs":1766700000000,"appVersionCode":19"""))
    }
}
