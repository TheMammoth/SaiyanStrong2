package com.saiyanstrong.data.backup

import com.saiyanstrong.domain.util.BackupRules
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The backup file outlives every version of the app: a name in it never changes. */
class BackupFormatTest {
    /** Like the one of `BackupSerializer`. */
    private val json = Json { ignoreUnknownKeys = true }

    private val oldPayload = """
        "sessions":[{"id":1,"dateMs":1766000000000,"durationMs":3600000,"totalVolumeKg":500.0,"powerEarned":625,"notes":"","title":"Leg day"}],
        "exerciseLogs":[{"id":2,"sessionId":1,"exerciseId":3,"orderIndex":0}],
        "setLogs":[{"id":4,"exerciseLogId":2,"setNumber":1,"weightKg":100.0,"reps":5,"rpe":8.0,"isFailure":false,"volumeKg":500.0,"timestampMs":1766000000000}],
        "templates":[],"templateExercises":[],"bodyWeightLogs":[],"exerciseRestTimerOverrides":[],
        "lifetimePowerEarned":625,"useFemaleDotsFormula":false,"defaultRestSeconds":120
    """

    @Test
    fun `an old backup without settings changes none`() {
        val old = json.decodeFromString<BackupEnvelope>("""{"timestampMs":1766000000000,"appVersionCode":197,"payload":{$oldPayload}}""")
        assertNull(old.payload.settings)
        assertEquals(100.0, old.payload.setLogs.single().weightKg, 0.0)
    }

    @Test
    fun `a setting that is missing or not known yet does no harm`() {
        val settings = json.decodeFromString<BackupEnvelope>(
            """{"timestampMs":1766000000000,"appVersionCode":198,"payload":{$oldPayload,"settings":{"look":"NIGHT","dropSoundEnabled":false,"later":1}}}"""
        ).payload.settings!!
        assertEquals("NIGHT", settings.look)
        assertEquals(false, settings.dropSoundEnabled)
        assertNull(settings.restVibrationEnabled)
    }

    @Test
    fun `the time and the version are the first two values of the file`() {
        val payload = json.decodeFromString<BackupPayload>("{$oldPayload}")
        assertEquals(BackupRules.Header(1766700000000L, 198), BackupRules.header(json.encodeToString(BackupEnvelope(1766700000000L, 198, payload)).take(1024)))
    }
}
