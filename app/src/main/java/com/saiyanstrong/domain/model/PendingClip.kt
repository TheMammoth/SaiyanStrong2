package com.saiyanstrong.domain.model

import com.saiyanstrong.domain.util.GravityReading
import kotlinx.serialization.Serializable

/**
 * A filmed video that isn't analysed yet, as a set of the running workout knows it. Part of the workout's file: a new field needs
 * a default. [fileName] is its identity, the file is in the folder of the clips.
 */
@Serializable
data class FilmedClip(
    val fileName: String,
    val filmedMs: Long,
    /** The part to analyse; [trimEndMs] 0 = not trimmed yet. */
    val trimStartMs: Long = 0,
    val trimEndMs: Long = 0
)

/** The clip of a finished workout; [setLogId] null = its set isn't there any more. */
data class PendingClip(
    val id: Long,
    val setLogId: Long?,
    val exerciseId: Int,
    /** The time of its set: finds the set again after a backup was restored. */
    val setMs: Long,
    val clip: FilmedClip,
    /** From then on the app asks whether to delete it. */
    val askMs: Long
)

/** What is kept in a small file next to the clip, so analysing it later gives the same numbers. A new field needs a default. */
@Serializable
data class ClipInfo(
    val exerciseId: Int,
    val weightKg: Double,
    val reps: Int,
    val setMs: Long,
    val filmedMs: Long,
    /** How the phone was held, with the times of the same clock as [videoStartUptimeNs]. */
    val gravity: List<GravityReading> = emptyList(),
    val videoStartUptimeNs: Long = 0,
    val camera: ClipCamera? = null,
    val plateDiameterCm: Double? = null,
    val lifterFacesRight: Boolean? = null
)

/** [com.saiyanstrong.domain.util.CameraInUse] as it is written in the file. */
@Serializable
data class ClipCamera(
    val lensId: String? = null, val focalMm: Double = 0.0, val sensorWidthMm: Double = 0.0,
    val videoHeightPx: Int? = null, val maxFramesPerSecond: Int? = null
)

/** A clip ready to be analysed. */
data class OpenedClip(val path: String, val clip: FilmedClip, val info: ClipInfo)
