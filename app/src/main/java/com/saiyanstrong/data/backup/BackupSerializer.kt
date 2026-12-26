package com.saiyanstrong.data.backup

import androidx.room.withTransaction
import com.saiyanstrong.data.datastore.UserPreferencesDataStore
import com.saiyanstrong.data.local.AppDatabase
import com.saiyanstrong.data.local.dao.BarPathMetricsDao
import com.saiyanstrong.data.local.dao.VideoAnalysisDao
import com.saiyanstrong.data.local.dao.BodyWeightDao
import com.saiyanstrong.data.local.dao.ExerciseDao
import com.saiyanstrong.data.local.dao.ExerciseLogDao
import com.saiyanstrong.data.local.dao.PendingClipDao
import com.saiyanstrong.data.local.dao.ProgramDao
import com.saiyanstrong.data.local.dao.SessionDao
import com.saiyanstrong.data.local.dao.SetLogDao
import com.saiyanstrong.data.local.dao.TemplateDao
import com.saiyanstrong.data.local.dao.findSetsAgain
import com.saiyanstrong.data.local.entity.BarPathMetricsEntity
import com.saiyanstrong.data.local.entity.VideoAnalysisEntity
import com.saiyanstrong.data.local.entity.BodyWeightEntity
import com.saiyanstrong.data.local.entity.ExerciseLogEntity
import com.saiyanstrong.data.local.entity.ProgramDayEntity
import com.saiyanstrong.data.local.entity.ProgramEntity
import com.saiyanstrong.data.local.entity.ProgramRunEntity
import com.saiyanstrong.data.local.entity.ProgramRunLoadEntity
import com.saiyanstrong.data.local.entity.SessionEntity
import com.saiyanstrong.data.local.entity.SetLogEntity
import com.saiyanstrong.data.local.entity.TemplateEntity
import com.saiyanstrong.data.local.entity.TemplateExerciseEntity
import com.saiyanstrong.data.local.entity.TemplateSetEntity
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupSerializer @Inject constructor(
    private val appDatabase: AppDatabase,
    private val sessionDao: SessionDao,
    private val exerciseLogDao: ExerciseLogDao,
    private val setLogDao: SetLogDao,
    private val templateDao: TemplateDao,
    private val programDao: ProgramDao,
    private val bodyWeightDao: BodyWeightDao,
    private val exerciseDao: ExerciseDao,
    private val barPathMetricsDao: BarPathMetricsDao,
    private val videoAnalysisDao: VideoAnalysisDao,
    private val pendingClipDao: PendingClipDao,
    private val bodyProfileDao: com.saiyanstrong.data.local.dao.BodyProfileDao,
    private val exerciseRomDao: com.saiyanstrong.data.local.dao.ExerciseRomDao,
    private val liftStyleDao: com.saiyanstrong.data.local.dao.LiftStyleDao,
    private val userPreferencesDataStore: UserPreferencesDataStore
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun buildPayload(): BackupPayload = BackupPayload(
        sessions = sessionDao.getAll().first().map { it.toDto() },
        exerciseLogs = exerciseLogDao.getAll().first().map { it.toDto() },
        setLogs = setLogDao.getAll().first().map { it.toDto() },
        templates = templateDao.getAllTemplates().first().map { it.toDto() },
        templateExercises = templateDao.getAllTemplateExercises().first().map { it.toDto() },
        bodyWeightLogs = bodyWeightDao.getAll().first().map { it.toDto() },
        exerciseRestTimerOverrides = exerciseDao.getAll().first()
            .mapNotNull { entity ->
                entity.restTimerSec?.let { ExerciseRestTimerOverrideDto(entity.id, it) }
            },
        lifetimePowerEarned = userPreferencesDataStore.lifetimePowerEarned.first(),
        useFemaleDotsFormula = userPreferencesDataStore.useFemaleDotsFormula.first(),
        defaultRestSeconds = userPreferencesDataStore.defaultRestSeconds.first(),
        barPathMetrics = barPathMetricsDao.getAll().first().map { it.toDto() },
        videoAnalyses = videoAnalysisDao.getAll().first().map { it.toDto() },
        bodyProfiles = bodyProfileDao.getAll().first().map { it.toDto() },
        exerciseRoms = exerciseRomDao.getAll().first().map { ExerciseRomDto(it.exerciseId, it.romCm, it.source, it.measuredAtMs, it.styleId) },
        liftStyles = liftStyleDao.getAll().first().map {
            LiftStyleDto(it.id, it.exerciseId, it.name, it.role, it.barPosition, it.squatHipCm, it.arch, it.gripWidthCm, it.stance, it.repStop, it.archived, it.kneeTravelCm)
        },
        templateSets = templateDao.getAllTemplateSets().first().map { it.toDto() },
        exerciseFixedMaxes = exerciseDao.getAll().first().mapNotNull { entity ->
            entity.fixedMaxKg?.let { ExerciseFixedMaxDto(entity.id, it) }
        },
        exerciseNotes = exerciseDao.getNotes().first().map { ExerciseNoteDto(it.exerciseId, it.note, it.updatedMs) },
        programs = programDao.getPrograms().first().map {
            ProgramDto(it.id, it.name, it.description, it.createdMs, it.builtInKey, it.weeks, it.daysPerWeek)
        },
        programDays = programDao.getDays().first().map { ProgramDayDto(it.id, it.programId, it.week, it.day, it.templateId) },
        programRuns = programDao.getRuns().first().map {
            ProgramRunDto(it.id, it.programId, it.startedMs, it.finishedMs, it.currentWeek, it.currentDay)
        },
        programRunLoads = programDao.getRunLoads().first().map { ProgramRunLoadDto(it.runId, it.exerciseId, it.addedKg) },
        warmupSettings = userPreferencesDataStore.warmupSettings.first(),
        settings = userPreferencesDataStore.settingsForBackup()
    )

    fun encode(envelope: BackupEnvelope): String = json.encodeToString(envelope)

    fun decode(jsonString: String): BackupEnvelope = json.decodeFromString(jsonString)

    suspend fun restore(payload: BackupPayload) {
        appDatabase.withTransaction {
            setLogDao.deleteAll()
            exerciseLogDao.deleteAll()
            sessionDao.deleteAll()
            programDao.deleteAll()
            templateDao.deleteAllSets()
            templateDao.deleteAllExercises()
            templateDao.deleteAll()
            bodyWeightDao.deleteAll()
            barPathMetricsDao.deleteAll()
            videoAnalysisDao.deleteAll()
            bodyProfileDao.deleteAll()
            exerciseRomDao.deleteAll()
            liftStyleDao.deleteAll()

            sessionDao.insertAll(payload.sessions.map { it.toEntity() })
            exerciseLogDao.insertAll(payload.exerciseLogs.map { it.toEntity() })
            setLogDao.insertAll(payload.setLogs.map { it.toEntity() })
            templateDao.insertAll(payload.templates.map { it.toEntity() })
            templateDao.insertExercises(payload.templateExercises.map { it.toEntity() })
            templateDao.insertSets(payload.templateSets.map { it.toEntity() })
            programDao.insertAll(
                payload.programs.map { ProgramEntity(it.id, it.name, it.description, it.createdMs, it.builtInKey, it.weeks, it.daysPerWeek) }
            )
            programDao.insertDays(payload.programDays.map { ProgramDayEntity(it.id, it.programId, it.week, it.day, it.templateId) })
            programDao.insertRuns(
                payload.programRuns.map { ProgramRunEntity(it.id, it.programId, it.startedMs, it.finishedMs, it.currentWeek, it.currentDay) }
            )
            programDao.insertRunLoads(payload.programRunLoads.map { ProgramRunLoadEntity(it.runId, it.exerciseId, it.addedKg) })
            bodyWeightDao.insertAll(payload.bodyWeightLogs.map { it.toEntity() })
            bodyProfileDao.insertAll(payload.bodyProfiles.map { it.toEntity() })
            liftStyleDao.insertMissing(
                payload.liftStyles.map {
                    com.saiyanstrong.data.local.entity.LiftStyleEntity(
                        it.id, it.exerciseId, it.name, it.role, it.barPosition, it.squatHipCm, it.arch, it.gripWidthCm,
                        it.stance, it.repStop, it.archived, it.kneeTravelCm
                    )
                } + com.saiyanstrong.data.local.entity.LiftStyleEntity.DEFAULTS // for backups made before styles
            )
            exerciseRomDao.insertAll(
                payload.exerciseRoms.map {
                    com.saiyanstrong.data.local.entity.ExerciseRomEntity(it.exerciseId, it.styleId, it.romCm, it.source, it.measuredAtMs)
                }
            )

            // Pre-v0.25.0 backups have no exerciseId on bar path rows — resolve it from the
            // payload itself (set -> exercise_log -> exercise_id) rather than a DB query,
            // since these lists are already in memory here.
            val exerciseLogIdToExerciseId = payload.exerciseLogs.associate { it.id to it.exerciseId }
            val setLogIdToExerciseLogId = payload.setLogs.associate { it.id to it.exerciseLogId }
            videoAnalysisDao.insertAll(payload.videoAnalyses.map { it.toEntity() })
            barPathMetricsDao.insertAll(
                payload.barPathMetrics.map { dto ->
                    val resolvedExerciseId = dto.exerciseId.takeIf { it != 0 }
                        ?: dto.setLogId?.let { setLogIdToExerciseLogId[it] }?.let { exerciseLogIdToExerciseId[it] }
                        ?: 0
                    dto.toEntity(resolvedExerciseId)
                }
            )

            payload.exerciseRestTimerOverrides.forEach { override ->
                exerciseDao.updateRestTimer(override.exerciseId, override.restTimerSec)
            }
            exerciseDao.clearFixedMaxes()
            payload.exerciseFixedMaxes.forEach { exerciseDao.updateFixedMax(it.exerciseId, it.maxKg) }
            exerciseDao.deleteAllNotes()
            exerciseDao.insertNotes(
                payload.exerciseNotes.map { com.saiyanstrong.data.local.entity.ExerciseNoteEntity(it.exerciseId, it.note, it.updatedMs) }
            )
            // The videos that aren't analysed yet stay on the phone and lost their sets above.
            pendingClipDao.findSetsAgain()
        }
        userPreferencesDataStore.setLifetimePowerEarned(payload.lifetimePowerEarned)
        userPreferencesDataStore.setUseFemaleDotsFormula(payload.useFemaleDotsFormula)
        userPreferencesDataStore.setDefaultRestSeconds(payload.defaultRestSeconds)
        payload.warmupSettings?.let { userPreferencesDataStore.setWarmupSettings(it) }
        payload.settings?.let { userPreferencesDataStore.restoreSettings(it) }
    }

    private fun SessionEntity.toDto() = SessionDto(id, dateMs, durationMs, totalVolumeKg, powerEarned, notes, title, programDayId)
    private fun SessionDto.toEntity() = SessionEntity(id, dateMs, durationMs, totalVolumeKg, powerEarned, notes, title, programDayId)

    private fun ExerciseLogEntity.toDto() = ExerciseLogDto(id, sessionId, exerciseId, orderIndex, supersetGroup)
    private fun ExerciseLogDto.toEntity() = ExerciseLogEntity(id, sessionId, exerciseId, orderIndex, supersetGroup)

    private fun SetLogEntity.toDto() = SetLogDto(id, exerciseLogId, setNumber, weightKg, reps, rpe, isFailure, volumeKg, timestampMs, setType, styleId)
    private fun SetLogDto.toEntity() = SetLogEntity(id, exerciseLogId, setNumber, weightKg, reps, rpe, isFailure, volumeKg, timestampMs, setType, styleId)

    private fun TemplateEntity.toDto() = TemplateDto(id, name, createdMs, isFromCoach)
    private fun TemplateDto.toEntity() = TemplateEntity(id, name, createdMs, isFromCoach)

    private fun TemplateExerciseEntity.toDto() = TemplateExerciseDto(id, templateId, exerciseId, orderIndex, note, supersetGroup, progressionKg)
    private fun TemplateExerciseDto.toEntity() = TemplateExerciseEntity(id, templateId, exerciseId, orderIndex, note, supersetGroup, progressionKg)

    private fun TemplateSetEntity.toDto() = TemplateSetDto(
        id, templateExerciseId, setNumber, setType, repsMin, repsMax, isAmrap, loadMode, targetKg, targetPercent, targetRpe, restSec
    )
    private fun TemplateSetDto.toEntity() = TemplateSetEntity(
        id, templateExerciseId, setNumber, setType, repsMin, repsMax, isAmrap, loadMode, targetKg, targetPercent, targetRpe, restSec
    )

    private fun BodyWeightEntity.toDto() = BodyWeightDto(id, dateMs, weightKg)
    private fun BodyWeightDto.toEntity() = BodyWeightEntity(id, dateMs, weightKg)

    private fun com.saiyanstrong.data.local.entity.BodyProfileEntity.toDto() = BodyProfileDto(
        id, measuredAtMs, heightCm, knuckleHeightCm, shoulderHeightCm, upperArmCm, forearmCm, footLeverCm,
        kneeHeightCm, hipHeightCm, calfRangeCm, curlRangeCm, squatHipCm, kneeTravelCm
    )
    private fun BodyProfileDto.toEntity() = com.saiyanstrong.data.local.entity.BodyProfileEntity(
        id, measuredAtMs, heightCm, knuckleHeightCm, shoulderHeightCm, upperArmCm, forearmCm, footLeverCm,
        kneeHeightCm, hipHeightCm, calfRangeCm, curlRangeCm, squatHipCm, kneeTravelCm
    )

    private fun BarPathMetricsEntity.toDto() = BarPathMetricsDto(
        id, setLogId, exerciseId, createdAtMs, peakVelocityMs, meanConcentricVelocityMs,
        peakPowerWatts, meanPowerWatts, rangeOfMotionCm, barPathDeviationCm, velocityZone, details, analysisId
    )
    private fun BarPathMetricsDto.toEntity(resolvedExerciseId: Int) = BarPathMetricsEntity(
        id, setLogId, resolvedExerciseId, createdAtMs.takeIf { it != 0L } ?: System.currentTimeMillis(),
        peakVelocityMs, meanConcentricVelocityMs, peakPowerWatts, meanPowerWatts,
        rangeOfMotionCm, barPathDeviationCm, velocityZone, details, analysisId
    )

    private fun VideoAnalysisEntity.toDto() =
        VideoAnalysisDto(
            id, setLogId, exerciseId, createdAtMs, videoPath, trimStartUs, trimEndUs,
            confidenceLevel, camShiftPct, rejectedFrac, medianInliers,
            thumbnailPath, trackPath, videoStartUs, metersPerPixel, massKg, isPr, isGallery,
            velocityLoss, rep1MeanVelocityMs
        )
    private fun VideoAnalysisDto.toEntity() =
        VideoAnalysisEntity(
            id, setLogId, exerciseId, createdAtMs, videoPath, trimStartUs, trimEndUs,
            confidenceLevel, camShiftPct, rejectedFrac, medianInliers,
            thumbnailPath, trackPath, videoStartUs, metersPerPixel, massKg, isPr, isGallery,
            velocityLoss, rep1MeanVelocityMs
        )
}
