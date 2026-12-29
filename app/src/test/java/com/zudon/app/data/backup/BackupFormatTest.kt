package com.zudon.app.data.backup

import com.zudon.app.BuildConfig
import com.zudon.app.domain.model.AppLook
import com.zudon.app.domain.model.BarPosition
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.StyleRole
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.VelocityZone
import com.zudon.app.domain.util.BackupRules
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MvtLift
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertNull(settings.openingSoundEnabled)
    }

    @Test
    fun `the time and the version are the first two values of the file`() {
        val payload = json.decodeFromString<BackupPayload>("{$oldPayload}")
        assertEquals(BackupRules.Header(1766700000000L, 198), BackupRules.header(json.encodeToString(BackupEnvelope(1766700000000L, 198, payload)).take(1024)))
    }

    /** A small backup, written the way v0.152.0 (package com.saiyanstrong) writes one. The new app must read it. */
    private val v152 = """
        {"timestampMs":1766700000000,"appVersionCode":198,"payload":{
        "sessions":[{"id":1,"dateMs":1766000000000,"durationMs":3600000,"totalVolumeKg":500.0,"powerEarned":625,"notes":"","title":"Leg day","programDayId":21}],
        "exerciseLogs":[{"id":2,"sessionId":1,"exerciseId":3,"orderIndex":0,"supersetGroup":1}],
        "setLogs":[{"id":4,"exerciseLogId":2,"setNumber":1,"weightKg":100.0,"reps":5,"rpe":null,"isFailure":false,"volumeKg":500.0,"timestampMs":1766000000000,"setType":"WARMUP","styleId":31}],
        "templates":[{"id":10,"name":"Squat day","createdMs":1765000000000}],
        "templateExercises":[{"id":11,"templateId":10,"exerciseId":3,"orderIndex":0,"progressionKg":2.5}],
        "bodyWeightLogs":[{"id":5,"dateMs":1766000000000,"weightKg":90.5}],
        "exerciseRestTimerOverrides":[{"exerciseId":3,"restTimerSec":300}],
        "lifetimePowerEarned":625,"useFemaleDotsFormula":false,"defaultRestSeconds":120,
        "barPathMetrics":[{"id":41,"setLogId":4,"exerciseId":3,"createdAtMs":1766000000000,"peakVelocityMs":0.9,"meanConcentricVelocityMs":0.5,"peakPowerWatts":900.0,"meanPowerWatts":500.0,"rangeOfMotionCm":58.0,"barPathDeviationCm":2.0,"velocityZone":"STRENGTH_SPEED","analysisId":40}],
        "videoAnalyses":[{"id":40,"setLogId":4,"exerciseId":3,"createdAtMs":1766000000000,"videoPath":"/data/user/0/com.saiyanstrong/files/analyses/40.mp4","trimStartUs":0,"trimEndUs":5000000,"confidenceLevel":"GREEN","massKg":100.0}],
        "bodyProfiles":[{"id":1,"measuredAtMs":1766000000000,"heightCm":180.0}],
        "exerciseRoms":[{"exerciseId":3,"romCm":58.0,"source":"TAPE","measuredAtMs":1766000000000,"styleId":31}],
        "liftStyles":[{"id":31,"exerciseId":3,"name":"Low bar","role":"COMPETITION","barPosition":"LOW_BAR"}],
        "templateSets":[{"id":12,"templateExerciseId":11,"setNumber":1,"setType":"WORK","repsMin":5,"repsMax":5,"loadMode":"PERCENT","targetPercent":80.0}],
        "exerciseFixedMaxes":[{"exerciseId":3,"maxKg":200.0}],
        "exerciseNotes":[{"exerciseId":3,"note":"Belt","updatedMs":1766000000000}],
        "programs":[{"id":20,"name":"Block","createdMs":1765000000000,"weeks":4,"daysPerWeek":3}],
        "programDays":[{"id":21,"programId":20,"week":1,"day":1,"templateId":10}],
        "programRuns":[{"id":22,"programId":20,"startedMs":1765000000000,"currentWeek":1,"currentDay":2}],
        "programRunLoads":[{"runId":22,"exerciseId":3,"addedKg":2.5}],
        "settings":{"restTimerSoundsEnabled":false,"plateDiameterCm":45.0,"look":"NIGHT","mvtOverrides":"SQUAT:0.3","closedProgramRunId":22}}}
    """

    @Test
    fun `a backup of the old app is read by the new one`() {
        val backup = json.decodeFromString<BackupEnvelope>(v152)
        val payload = backup.payload
        assertEquals(198, backup.appVersionCode)
        assertEquals(21L, payload.sessions.single().programDayId)
        assertEquals("WARMUP", payload.setLogs.single().setType)
        assertEquals(31L, payload.setLogs.single().styleId)
        assertEquals(2.5, payload.templateExercises.single().progressionKg!!, 0.0)
        assertEquals(80.0, payload.templateSets.single().targetPercent!!, 0.0)
        assertEquals(40L, payload.barPathMetrics.single().analysisId)
        assertEquals("GREEN", payload.videoAnalyses.single().confidenceLevel)
        assertEquals("Low bar", payload.liftStyles.single().name)
        assertEquals(null, payload.liftStyles.single().stanceWidthCm)
        assertEquals("Belt", payload.exerciseNotes.single().note)
        assertEquals(200.0, payload.exerciseFixedMaxes.single().maxKg, 0.0)
        assertEquals(2.5, payload.programRunLoads.single().addedKg, 0.0)
        assertEquals("SQUAT:0.3", payload.settings!!.mvtOverrides)
        assertEquals(false, payload.settings!!.restTimerSoundsEnabled)
        // The stored names of the enums: renaming one of these constants breaks old backups.
        SetType.valueOf(payload.setLogs.single().setType)
        TargetLoad.valueOf(payload.templateSets.single().loadMode)
        VelocityZone.valueOf(payload.barPathMetrics.single().velocityZone)
        ConfidenceLevel.valueOf(payload.videoAnalyses.single().confidenceLevel!!)
        StyleRole.valueOf(payload.liftStyles.single().role)
        BarPosition.valueOf(payload.liftStyles.single().barPosition!!)
        RomSource.valueOf(payload.exerciseRoms.single().source)
        AppLook.valueOf(payload.settings!!.look!!)
        MvtLift.valueOf(payload.settings!!.mvtOverrides!!.substringBefore(':'))
    }

    @Test
    fun `the old app never counts as newer`() = assertTrue(json.decodeFromString<BackupEnvelope>(v152).appVersionCode < BuildConfig.VERSION_CODE)
}
