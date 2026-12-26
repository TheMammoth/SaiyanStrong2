package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

/** Also part of the file of a running workout ([WorkoutDraft]): a new field needs a default. */
@Serializable
data class SetLog(
    val id: Long = 0,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val rpe: Float? = null,
    val isFailure: Boolean = false,
    val volumeKg: Double = weightKg * reps,
    val timestampMs: Long = System.currentTimeMillis(),
    val setType: SetType = SetType.WORK,
    /** Active workout only (not stored on the set): a video analysis saved for this set before the
     * session exists; linked to the set when the session is saved. */
    val analysisId: Long? = null,
    /** Active workout only: its video that isn't analysed yet. */
    val clip: FilmedClip? = null,
    /** How the lift was done ([LiftStyle.id]); null = not tagged. */
    val styleId: Long? = null,
    /** Active workout only: the row this set was ticked in, so it can be unticked. */
    val row: OpenRow? = null
)
