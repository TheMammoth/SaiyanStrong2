package com.saiyanstrong.domain.model

/** One rep sent for a Coach summary: its metrics plus the context needed to read them. */
data class CoachSummaryRequest(
    /** Exercise name, e.g. "Deadlift (Barbell)". */
    val lift: String,
    val loadKg: Double,
    /** RPE the user logged for the set; null when none was logged (e.g. a standalone analysis). */
    val rpe: Float?,
    /** Turns horizontal drift (+ = right of the frame) into towards/away from the body. */
    val lifterFacesRight: Boolean,
    val metrics: RepMetrics
)
