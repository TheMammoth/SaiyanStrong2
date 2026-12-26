package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.NewVideoAnalysis
import com.saiyanstrong.domain.model.SavedVideoRep
import com.saiyanstrong.domain.model.VideoAnalysisRecord
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.VideoAnalysisUpdate
import kotlinx.coroutines.flow.Flow

interface BarPathRepository {
    /**
     * Saves one analysed video and its reps. [setLogId] null = not linked to a logged set. A set keeps
     * only its latest analysis (an older one and its reps are replaced). [trimStartUs]/[trimEndUs] =
     * the part of the video that was analysed.
     */
    /** Saves one analysed video and its reps; returns the analysis id. A set keeps at most one
     * analysis (an older one for the same set is replaced). */
    suspend fun saveVideoAnalysis(analysis: NewVideoAnalysis): Long
    /** Replaces the numbers, reps, scale and track of a saved analysis; false when it no longer exists. */
    suspend fun updateVideoAnalysis(update: VideoAnalysisUpdate): Boolean
    /** Another exercise for a video without a set. */
    suspend fun changeExercise(id: Long, exerciseId: Int)
    /** The PR badge, and how far the numbers can be trusted (null = as it was). */
    suspend fun updateChecks(id: Long, isPr: Boolean, confidence: com.saiyanstrong.domain.util.MeasurementConfidence?)
    suspend fun getVideoAnalysis(id: Long): VideoAnalysisRecord?
    /** The rep that was saved with the numbers: the fastest one. */
    suspend fun getBestRep(analysisId: Long): BarPathAnalysis?
    /** Set id → its analysis, for set rows (thumbnail + PR badge). */
    fun getAnalysisSummariesForSets(setLogIds: List<Long>): Flow<Map<Long, VideoAnalysisSummary>>
    /** Analysis id → summary (active workout, before the sets exist). */
    fun getAnalysisSummaries(ids: List<Long>): Flow<Map<Long, VideoAnalysisSummary>>
    /** Saved analyses of [exerciseId] for Duo mode whose video is on this phone, newest first. */
    fun getDuoCandidates(exerciseId: Int): Flow<List<com.saiyanstrong.domain.model.DuoCandidate>>
    /** The last analysed set of [exerciseId] at [massKg] (±2.5 kg) before [beforeMs], not [excludeId]. Here and
     * below, [styleIds] keeps only sets with one of these styles (null in the set = no style); null = all. */
    suspend fun getPreviousSameWeight(
        exerciseId: Int, massKg: Double, excludeId: Long, beforeMs: Long, styleIds: Set<Long?>?
    ): com.saiyanstrong.domain.model.PreviousSetSpeed?
    /** (weight, fastest rep mean velocity) per Measured/Estimated analysis of [exerciseId] since [sinceMs]. */
    suspend fun getLoadVelocityPoints(exerciseId: Int, sinceMs: Long, styleIds: Set<Long?>?): List<com.saiyanstrong.domain.util.LoadVelocityPoint>
    /** The newest [limit] Measured/Estimated analyses of [exerciseId] at [minKg] or more since [sinceMs]. */
    suspend fun getHeavyAnalyses(
        exerciseId: Int, sinceMs: Long, minKg: Double, styleIds: Set<Long?>, limit: Int
    ): List<com.saiyanstrong.domain.model.HeavyAnalysis>
    /** The tracked bar path saved at [trackPath]; null when the file is gone. */
    suspend fun loadTrack(trackPath: String): List<com.saiyanstrong.domain.model.BarPathSample>?
    /** Mean velocities of analysed RPE-10 singles of [exerciseId]. */
    suspend fun getRpe10SingleVelocities(exerciseId: Int, styleIds: Set<Long?>?): List<Double>
    /** Saved analyses for the recaps (exercise names filled in). */
    suspend fun getRecapAnalyses(): List<com.saiyanstrong.domain.model.RecapAnalysis>
    /** Every saved rep for the export, without workout analyses still waiting for their set. */
    suspend fun getSavedVideoReps(): List<SavedVideoRep>
    suspend fun deleteVideoAnalysis(id: Long)
    /** Drops workout analyses whose workout was never saved, then returns every media path still in use. */
    suspend fun pruneAndListMediaPaths(staleBeforeMs: Long): Set<String>
    fun getBarPathMetrics(setLogId: Long): Flow<BarPathAnalysis?>
    fun getBarPathMetricsForSets(setLogIds: List<Long>): Flow<Map<Long, BarPathAnalysis>>
    suspend fun deleteBarPathMetrics(setLogId: Long)

    fun getFreestandingAnalysesForExercise(exerciseId: Int): Flow<List<TimestampedBarPathAnalysis>>
    fun getFreestandingCountThisMonth(): Flow<Int>
}

/** A freestanding analysis has no set to hang a date off of, so it carries its own timestamp. */
data class TimestampedBarPathAnalysis(val createdAtMs: Long, val analysis: BarPathAnalysis)
