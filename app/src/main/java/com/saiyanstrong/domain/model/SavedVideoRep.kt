package com.saiyanstrong.domain.model

/** A rep kept from a video analysis: the set's fastest one ([analysisId] null = saved before analyses were kept). */
data class SavedVideoRep(
    val createdAtMs: Long,
    val analysisId: Long?,
    val setLogId: Long?,
    val exerciseName: String,
    val meanVelocityMs: Double,
    val peakVelocityMs: Double,
    val romCm: Double,
    /** GREEN / AMBER / RED; null = not known (old analyses). */
    val confidence: String?
)
