package com.zudon.app.data.backup

import com.zudon.app.data.local.entity.RepDetailColumns
import kotlinx.serialization.Serializable

@Serializable
data class BackupEnvelope(
    val timestampMs: Long,
    val appVersionCode: Int,
    val payload: BackupPayload
)

@Serializable
data class BackupPayload(
    val sessions: List<SessionDto>,
    val exerciseLogs: List<ExerciseLogDto>,
    val setLogs: List<SetLogDto>,
    val templates: List<TemplateDto>,
    val templateExercises: List<TemplateExerciseDto>,
    val bodyWeightLogs: List<BodyWeightDto>,
    val exerciseRestTimerOverrides: List<ExerciseRestTimerOverrideDto>,
    val lifetimePowerEarned: Int,
    val useFemaleDotsFormula: Boolean,
    val defaultRestSeconds: Int,
    val barPathMetrics: List<BarPathMetricsDto> = emptyList(),
    // v12+: one row per analysed video; absent in older backups.
    val videoAnalyses: List<VideoAnalysisDto> = emptyList(),
    // v16+: body measurements; absent in older backups.
    val bodyProfiles: List<BodyProfileDto> = emptyList(),
    // v17+: ranges of motion measured by hand; absent in older backups.
    val exerciseRoms: List<ExerciseRomDto> = emptyList(),
    // v20+: lift styles; absent in older backups.
    val liftStyles: List<LiftStyleDto> = emptyList(),
    // v23+: planned sets of templates and fixed maxes; absent in older backups.
    val templateSets: List<TemplateSetDto> = emptyList(),
    val exerciseFixedMaxes: List<ExerciseFixedMaxDto> = emptyList(),
    // v24+: the user's notes on exercises; absent in older backups.
    val exerciseNotes: List<ExerciseNoteDto> = emptyList(),
    // v25+: programs, their days and the runs; absent in older backups.
    val programs: List<ProgramDto> = emptyList(),
    val programDays: List<ProgramDayDto> = emptyList(),
    val programRuns: List<ProgramRunDto> = emptyList(),
    val programRunLoads: List<ProgramRunLoadDto> = emptyList(),
    // v0.130.0+: the remembered warm-ups, the JSON of the app settings; null = not in the backup.
    val warmupSettings: String? = null,
    // v0.152.0+: the settings; null = an older backup, the phone's settings stay.
    val settings: SettingsDto? = null
)

@Serializable
data class SessionDto(
    val id: Long,
    val dateMs: Long,
    val durationMs: Long,
    val totalVolumeKg: Double,
    val powerEarned: Int,
    val notes: String,
    val title: String,
    val programDayId: Long? = null
)

@Serializable
data class ExerciseLogDto(
    val id: Long,
    val sessionId: Long,
    val exerciseId: Int,
    val orderIndex: Int,
    val supersetGroup: Int? = null
)

@Serializable
data class SetLogDto(
    val id: Long,
    val exerciseLogId: Long,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val rpe: Float?,
    val isFailure: Boolean,
    val volumeKg: Double,
    val timestampMs: Long,
    val setType: String = "WORK",
    val styleId: Long? = null
)

@Serializable
data class TemplateDto(
    val id: Long,
    val name: String,
    val createdMs: Long,
    val isFromCoach: Boolean = false
)

@Serializable
data class TemplateExerciseDto(
    val id: Long,
    val templateId: Long,
    val exerciseId: Int,
    val orderIndex: Int,
    val note: String? = null,
    val supersetGroup: Int? = null,
    val progressionKg: Double? = null
)

@Serializable
data class ProgramDto(
    val id: Long,
    val name: String,
    val description: String = "",
    val createdMs: Long,
    val builtInKey: String? = null,
    val weeks: Int,
    val daysPerWeek: Int
)

@Serializable
data class ProgramDayDto(
    val id: Long,
    val programId: Long,
    val week: Int,
    val day: Int,
    val templateId: Long
)

@Serializable
data class ProgramRunDto(
    val id: Long,
    val programId: Long,
    val startedMs: Long,
    val finishedMs: Long? = null,
    val currentWeek: Int,
    val currentDay: Int
)

@Serializable
data class ProgramRunLoadDto(
    val runId: Long,
    val exerciseId: Int,
    val addedKg: Double
)

@Serializable
data class TemplateSetDto(
    val id: Long,
    val templateExerciseId: Long,
    val setNumber: Int,
    val setType: String,
    val repsMin: Int,
    val repsMax: Int,
    val isAmrap: Boolean = false,
    val loadMode: String,
    val targetKg: Double? = null,
    val targetPercent: Double? = null,
    val targetRpe: Float? = null,
    val restSec: Int? = null
)

@Serializable
data class ExerciseFixedMaxDto(
    val exerciseId: Int,
    val maxKg: Double
)

@Serializable
data class ExerciseNoteDto(
    val exerciseId: Int,
    val note: String,
    val updatedMs: Long
)

@Serializable
data class BodyWeightDto(
    val id: Long,
    val dateMs: Long,
    val weightKg: Double
)

@Serializable
data class BodyProfileDto(
    val id: Long,
    val measuredAtMs: Long,
    val heightCm: Double,
    val knuckleHeightCm: Double? = null,
    val shoulderHeightCm: Double? = null,
    val upperArmCm: Double? = null,
    val forearmCm: Double? = null,
    val footLeverCm: Double? = null,
    val kneeHeightCm: Double? = null,
    val hipHeightCm: Double? = null,
    val calfRangeCm: Double? = null,
    val curlRangeCm: Double? = null,
    val squatHipCm: Double? = null,
    val kneeTravelCm: Double? = null
)

@Serializable
data class LiftStyleDto(
    val id: Long,
    val exerciseId: Int,
    val name: String,
    val role: String,
    val barPosition: String? = null,
    val squatHipCm: Double? = null,
    val arch: String? = null,
    val gripWidthCm: Double? = null,
    val stance: String? = null,
    val repStop: String? = null,
    val archived: Boolean = false,
    val kneeTravelCm: Double? = null,
    val stanceWidthCm: Double? = null
)

@Serializable
data class ExerciseRomDto(
    val exerciseId: Int,
    val romCm: Double,
    val source: String,
    val measuredAtMs: Long,
    /** v21+; 0 = no style. */
    val styleId: Long = 0
)

@Serializable
data class ExerciseRestTimerOverrideDto(
    val exerciseId: Int,
    val restTimerSec: Int
)

@Serializable
data class BarPathMetricsDto(
    val id: Long,
    val setLogId: Long? = null,
    // Defaulted so pre-v0.25.0 backups (always set-linked) still decode; real value is
    // backfilled at restore time from the set's exercise when this field is absent.
    val exerciseId: Int = 0,
    val createdAtMs: Long = 0L,
    val peakVelocityMs: Double,
    val meanConcentricVelocityMs: Double,
    val peakPowerWatts: Double,
    val meanPowerWatts: Double,
    val rangeOfMotionCm: Double,
    val barPathDeviationCm: Double,
    val velocityZone: String,
    // v0.74.0+: per-rep detail + time series; absent in older backups.
    val details: RepDetailColumns? = null,
    // v12+: the video analysis this rep belongs to.
    val analysisId: Long? = null
)

@Serializable
data class VideoAnalysisDto(
    val id: Long,
    val setLogId: Long? = null,
    val exerciseId: Int,
    val createdAtMs: Long,
    val videoPath: String? = null,
    val trimStartUs: Long,
    val trimEndUs: Long,
    val confidenceLevel: String? = null,
    val camShiftPct: Double? = null,
    val rejectedFrac: Double? = null,
    val medianInliers: Int? = null,
    // Paths point at files on the phone that made the backup; the video files aren't backed up.
    val thumbnailPath: String? = null,
    val trackPath: String? = null,
    val videoStartUs: Long? = null,
    val metersPerPixel: Double? = null,
    val massKg: Double? = null,
    val isPr: Boolean = false,
    val isGallery: Boolean = false,
    val velocityLoss: Double? = null,
    val rep1MeanVelocityMs: Double? = null
)
