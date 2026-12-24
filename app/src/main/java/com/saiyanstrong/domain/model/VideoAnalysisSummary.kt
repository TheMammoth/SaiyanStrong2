package com.saiyanstrong.domain.model

/** What a set row needs to show its video analysis: the thumbnail and the PR flag. */
data class VideoAnalysisSummary(
    val id: Long,
    val setLogId: Long?,
    val thumbnailPath: String?,
    val isPr: Boolean,
)

/** A saved video analysis with everything needed to reopen its result screen. */
data class VideoAnalysisRecord(
    val id: Long,
    val setLogId: Long?,
    val exerciseId: Int,
    val videoPath: String?,
    val trackPath: String?,
    /** Original-video time (µs) of the saved clip's t = 0 — the clip keeps only the trimmed part. */
    val videoStartUs: Long,
    val trimStartUs: Long,
    val trimEndUs: Long,
    val metersPerPixel: Double?,
    val massKg: Double?,
    val isPr: Boolean,
    val createdAtMs: Long = 0L,
)

/** A logged set with the context the video analysis needs. */
data class LoggedSet(
    val sessionId: Long,
    val exerciseId: Int,
    val set: SetLog,
    /** How many sets that exercise has in the session ("Set n/N"). */
    val setCount: Int = 1,
)

/** Everything saved for one analysed video (see [com.saiyanstrong.domain.repository.BarPathRepository.saveVideoAnalysis]). */
data class NewVideoAnalysis(
    /** Null while the set doesn't exist yet (active workout) — linked when the workout is saved. */
    val setLogId: Long?,
    val exerciseId: Int,
    val trimStartUs: Long,
    val trimEndUs: Long,
    val reps: List<BarPathAnalysis>,
    val confidence: com.saiyanstrong.domain.util.MeasurementConfidence?,
    val videoPath: String?,
    val thumbnailPath: String?,
    val trackPath: String?,
    val videoStartUs: Long?,
    val metersPerPixel: Double?,
    val massKg: Double?,
    val isPr: Boolean,
    val isGallery: Boolean,
    val velocityLoss: Double? = null,
    val rep1MeanVelocityMs: Double? = null,
)

/** A saved analysis worked out again with another scale; everything else about it stays. */
data class VideoAnalysisUpdate(
    val id: Long,
    val reps: List<BarPathAnalysis>,
    val confidence: com.saiyanstrong.domain.util.MeasurementConfidence?,
    val trackPath: String,
    val metersPerPixel: Double,
    val velocityLoss: Double?,
    val rep1MeanVelocityMs: Double?,
)

/** Rep 1's mean velocity of an earlier set ("+0.03 m/s vs 14 Dec"). */
data class PreviousSetSpeed(val rep1MeanVelocityMs: Double, val createdAtMs: Long)

/** A saved analysis that can be compared in Duo mode (same lift, has its clip and track). */
data class DuoCandidate(
    val id: Long,
    val createdAtMs: Long,
    val massKg: Double?,
    val meanVelocityMs: Double?,
)
