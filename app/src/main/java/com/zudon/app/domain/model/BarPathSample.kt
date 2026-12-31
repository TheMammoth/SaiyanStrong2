package com.zudon.app.domain.model

import com.zudon.app.domain.util.PhoneTilt

/** How one frame's camera movement was described: any flat view change, or only move, turn and zoom. */
enum class CameraModel { HOMOGRAPHY, SIMILARITY }

/**
 * One tracked video frame of the bar marker — pixel position + timestamp.
 *
 * @param apparentDiameterPx the marker blob's bounding-box diameter in that frame, used to
 * correct for depth drift (the bar moving toward/away from the camera during a rep, which
 * foreshortens apparent pixel displacement) — see [com.zudon.app.domain.util.ScaleCorrection].
 * Null when unavailable (e.g. hand-constructed test fixtures), or when dual-marker mode is
 * active (see [perFramePixelsPerMeter] below, which supersedes this heuristic entirely).
 * @param perFramePixelsPerMeter a directly-measured pixels-per-meter scale for this exact
 * frame, from the pixel distance between two tracked markers a known real-world distance apart
 * — a more accurate depth-drift correction than [apparentDiameterPx]'s single-marker size
 * heuristic, since it's a direct geometric measurement rather than an inferred proxy. Null for
 * single-marker tracking (the normal/legacy path, unaffected).
 * @param stableXPx/stableYPx the same point with camera motion removed — mapped into the rep's
 * first frame via background-feature stabilisation. Physics uses these when present; [xPx]/[yPx]
 * stay the raw on-screen position so the overlay still sits on the moving video. Null = no
 * stabilisation (old saved tracks, tests).
 * @param steadyXPx/steadyYPx where the bar is in the picture without the shake of the plate's edge, and
 * steadyStableXPx/steadyStableYPx the same place with the smoothed camera correction. Worked out by
 * [com.zudon.app.domain.util.SteadyTrack] from the raw places every time a track is read, and never saved. Null = not worked out.
 * @param interpolated true when the tracker lost the plate on this frame and the position was
 * interpolated from good neighbours — fine for the path, excluded from velocity/power peaks.
 * @param lowStability true when too few background features matched to measure camera motion on
 * this frame; the previous camera correction was reused.
 */
data class BarPathSample(
    val timestampMs: Long,
    val xPx: Double,
    val yPx: Double,
    val apparentDiameterPx: Double? = null,
    val perFramePixelsPerMeter: Double? = null,
    val stableXPx: Double? = null,
    val stableYPx: Double? = null,
    val interpolated: Boolean = false,
    val lowStability: Boolean = false,
    /** Camera homography of this frame, current → reference frame, row-major 3×3 in source px.
     * Its inverse maps reference-frame points (the stable path) onto this frame. Null = no motion data. */
    val homography: DoubleArray? = null,
    /** Template-match score of this frame, 1 on the tapped one (debug export, jump-gate anchor). Null = not from the hub tracker. */
    val confidence: Double? = null,
    /** RANSAC inliers of this frame's camera homography (debug export). Null = not measured. */
    val inliers: Int? = null,
    /** True = this frame's own homography passed the sanity checks; false = rejected, the last good one
     * was reused. Null = not measured (ORB skipped on this frame, or no motion data). */
    val homographyAccepted: Boolean? = null,
    /** Camera angle to the plate, the same for every frame of a track. Null = square on, or not known (old tracks). */
    val plateTilt: PlateTilt? = null,
    /** How the phone was held when the reference frame was filmed, the same for every frame. Null = gallery video or old track. */
    val phoneLean: PhoneTilt? = null,
    /** The app wasn't sure about the plate the scale comes from, the same for every frame. */
    val plateUnsure: Boolean = false,
    /** His arm gave the scale and his belt was followed, the same for every frame. Null = a plate did both. */
    val ruler: ArmRuler? = null,
    /** Model of this frame's own camera estimate, and the quarters of the picture its points cover (debug export). */
    val cameraModel: CameraModel? = null,
    val inlierQuarters: Int? = null,
    /** How clear the followed plate's edge is on this frame (0..1). Null = the edge wasn't followed (tracks before v0.124.0). */
    val edgeScore: Double? = null,
    /** The position comes from the plate's edge; false = from the pattern around its centre. */
    val byEdge: Boolean = false,
    /** Where the other of those two had the plate, video px. Null = it didn't see it. */
    val otherXPx: Double? = null,
    val otherYPx: Double? = null,
    /** The frame's real time in the video, not cut to whole milliseconds. Null = a track saved before this was kept. */
    val timestampUs: Long? = null,
    /** Which template the pattern was matched with: another number after a new tap. Null = the track doesn't say (before v0.170.5). */
    val templateNumber: Int? = null,
    val steadyXPx: Double? = null,
    val steadyYPx: Double? = null,
    val steadyStableXPx: Double? = null,
    val steadyStableYPx: Double? = null,
) {
    /** The most exact time there is for this frame (ms). */
    val exactMs: Double get() = timestampUs?.let { it / 1000.0 } ?: timestampMs.toDouble()

    /** Where to draw the bar in its own picture. */
    val pictureXPx: Double get() = steadyXPx ?: xPx
    val pictureYPx: Double get() = steadyYPx ?: yPx

    /** Where the bar is without the phone's movement: for the height, the speed, the sideways path and the drawn path. */
    val referenceXPx: Double get() = steadyStableXPx ?: stableXPx ?: pictureXPx
    val referenceYPx: Double get() = steadyStableYPx ?: stableYPx ?: pictureYPx
}
