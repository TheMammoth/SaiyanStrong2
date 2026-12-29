package com.zudon.app.domain.model

import com.zudon.app.domain.util.ConfidenceLevel

/** What a set row needs to show its video analysis: the thumbnail, the PR flag and what its power comes from. */
data class VideoAnalysisSummary(
    val id: Long,
    val setLogId: Long?,
    val thumbnailPath: String?,
    val isPr: Boolean,
    /** null = saved before the app knew how good a video was. */
    val confidence: ConfidenceLevel? = null,
    /** The weight at the time of the video. */
    val massKg: Double? = null,
    /** Average power of the fastest rep (see [com.zudon.app.domain.util.powerOf]). */
    val meanPowerWatts: Double? = null,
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
    /** false with no set = its workout is still running. */
    val isGallery: Boolean = false,
    /** As it was when the analysis was saved. */
    val confidence: com.zudon.app.domain.util.MeasurementConfidence? = null,
)

/** A logged set with the context the video analysis needs. */
data class LoggedSet(
    val sessionId: Long,
    val exerciseId: Int,
    val set: SetLog,
    /** Among the sets of that exercise in the session ("Set n/N"). */
    val place: com.zudon.app.domain.util.SetPlace,
)

/** Everything saved for one analysed video (see [com.zudon.app.domain.repository.BarPathRepository.saveVideoAnalysis]). */
data class NewVideoAnalysis(
    /** Null while the set doesn't exist yet (active workout) — linked when the workout is saved. */
    val setLogId: Long?,
    val exerciseId: Int,
    val trimStartUs: Long,
    val trimEndUs: Long,
    val reps: List<BarPathAnalysis>,
    val confidence: com.zudon.app.domain.util.MeasurementConfidence?,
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
    /** When it was filmed, for a video that was analysed later; null = now. */
    val createdAtMs: Long? = null,
)

/** A saved analysis worked out again with another scale; everything else about it stays. */
data class VideoAnalysisUpdate(
    val id: Long,
    val reps: List<BarPathAnalysis>,
    val confidence: com.zudon.app.domain.util.MeasurementConfidence?,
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
