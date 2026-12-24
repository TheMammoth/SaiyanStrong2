package com.saiyanstrong.presentation.screens.barpath

import android.graphics.Bitmap
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.DuoCandidate
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.PlateTilt
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TrackedFrame
import com.saiyanstrong.domain.util.RomWarning
import com.saiyanstrong.domain.util.DEFAULT_VELOCITY_LOSS_TARGET_PCT
import com.saiyanstrong.domain.util.GravityTimeline
import com.saiyanstrong.domain.util.GyroTimeline
import com.saiyanstrong.domain.util.PhoneTilt
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.util.PlateTiltCalculator
import com.saiyanstrong.util.barpath.LiveTrackEvent
import com.saiyanstrong.util.barpath.PlateCircle
import com.saiyanstrong.util.barpath.PlateEllipse
import kotlin.math.roundToInt
import com.saiyanstrong.util.barpath.scaleLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/**
 * RECORDING → TRIM (pick the part of the video to analyse) → PLAYER (video plays immediately; scrub + tap the bar to mark it, marker tracks live
 * from that point as playback loops) → optionally SCALE (tap plate edges + weight) → PROCESSING
 * (analyze the already-tracked samples) → RESULTS. Tracking streams in the background from the mark
 * time; those samples are reused by the analysis, so getting numbers never re-tracks. RESULTS → FIX_SCALE → RESULTS
 * corrects the plate size of a result.
 */
enum class CaptureStep { RECORDING, TRIM, PLAYER, PROCESSING, SCALE, RESULTS, FIX_SCALE, ERROR }

data class TapPoint(val xPx: Float, val yPx: Float)

/** Handed back to the active workout: [analysisId] belongs to set [setIndex] of [exerciseId]. */
data class WorkoutAnalysisLink(val exerciseId: Int, val setIndex: Int, val analysisId: Long, val setType: SetType)

/** Handed back to the active workout: set [setIndex] of [exerciseId] now has [reps] reps. */
data class WorkoutRepsUpdate(val exerciseId: Int, val setIndex: Int, val reps: Int)

/** After tracking: what the live analysis screen says is happening. */
enum class AnalysisPhase { FINDING_REPS, CALCULATING }

/** A plate outline in video px: [diameterVideo] is the axis nearest to horizontal, [heightVideo] the other one,
 * both turned by [rotationDeg]. A plate seen at an angle is an ellipse whose LONGEST axis is its true size.
 * [isCircle] = no rim was fitted, so resizing keeps it round. [angleTrusted] = enough of the rim was visible to
 * read the camera angle from it. */
data class PlateSelectionUi(
    val centerXVideo: Float,
    val centerYVideo: Float,
    val diameterVideo: Float,
    val heightVideo: Float = diameterVideo,
    val rotationDeg: Float = 0f,
    val isCircle: Boolean = false,
    val angleTrusted: Boolean = false,
    /** False = no plate was found here, this is a default-size guess the user hasn't moved yet. */
    val found: Boolean = true,
) {
    /** The true plate diameter in video px: sets the scale. */
    val longestVideo: Float get() = maxOf(diameterVideo, heightVideo)

    /** Camera angle to the plate; null = square on, or not known. */
    val tilt: PlateTilt?
        get() = if (angleTrusted) PlateTiltCalculator.compute(diameterVideo.toDouble(), heightVideo.toDouble(), rotationDeg.toDouble()) else null
}

/** The outline to show for a detected plate: its fitted rim, or the plain circle. */
internal fun PlateCircle.toSelection(): PlateSelectionUi = ellipse?.let {
    PlateSelectionUi(
        it.centerX.toFloat(), it.centerY.toFloat(), it.width.toFloat(), it.height.toFloat(), it.rotationDeg.toFloat(),
        angleTrusted = it.support >= PlateEllipse.MIN_ANGLE_SUPPORT
    )
} ?: PlateSelectionUi(centerX.toFloat(), centerY.toFloat(), (2 * radiusPx).toFloat(), isCircle = true, found = detected)

/** "Camera ≈ 18° off square" */
internal fun tiltLabel(angleDeg: Double): String = "Camera ≈ ${angleDeg.roundToInt()}° off square"

/** One of the two plate marks (bottom / top): where it was tapped, at what playback time, and the
 * selection outline it produced. */
data class PlateMark(
    val tap: TapPoint, val atMs: Long, val selection: PlateSelectionUi,
    /** How the phone was held on this frame (in-app recordings only). */
    val phoneLean: PhoneTilt? = null,
)

/** One rep of a set: its 1-based number + the analysis and per-frame path over that rep's concentric. */
data class RepResult(val index: Int, val analysis: BarPathAnalysis, val trackedFrames: List<TrackedFrame>)

data class BarPathCaptureUiState(
    val step: CaptureStep = CaptureStep.RECORDING,
    val videoPath: String? = null,
    /** Video length (ms); 0 = unknown (the trim step is then skipped). */
    val videoDurationMs: Long = 0L,
    /** TRIM: the part of the video everything after this step uses (ms). End 0 = to the end. */
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    /** TRIM: timeline strip, one frame per slot (null until that slot's frame is decoded). */
    val trimThumbnails: List<Bitmap?> = emptyList(),
    /** TRIM: AUTO pass running; its progress 0..1. */
    val isAutoTrimming: Boolean = false,
    val autoTrimProgress: Float = 0f,
    /** TRIM: a note from the AUTO pass (e.g. no clear movement found). */
    val trimMessage: String? = null,
    val calibrationFrame: Bitmap? = null,
    /** The tap (0 or 1) the video is being / was tracked from — its plate circle is drawn while
     * tracking. The track itself lives in the app-scoped runner. */
    val currentMarks: List<PlateMark> = emptyList(),
    /** Which way the lifter faces in the video — turns horizontal drift into towards/away from the body. */
    val lifterFacesRight: Boolean = true,
    /** Bar-path overlay / rep card coloured by speed (true) or one colour. Saved in DataStore. */
    val pathColorBySpeed: Boolean = true,
    /** Playback time (ms) of the first (bottom) mark — used to extract the scale-step still. */
    val markMs: Long? = null,
    /** SCALE step: the plate circle on the reference frame (rep 1's bottom tap), draggable to fix. Its
     * longest axis is the plate's diameter in video px. */
    val scaleCircle: PlateSelectionUi? = null,
    /** Every plate-sized circle found on the confirm frame — tap one to pick it. */
    val plateCandidates: List<PlateSelectionUi> = emptyList(),
    /** RESULTS — "Deadlift · Set 2/4 · Work · 250 kg × 1" (bottom-left of the video). */
    val resultLabel: String? = null,
    /** Real plate diameter (cm); prefilled from the last saved value. */
    val plateDiameterCm: String = "45",
    /** "1 px = 1.2 mm" — the scale the numbers were computed with (results debug line). */
    val scaleLabel: String? = null,
    val weightKgInput: String = "",
    /** Optional RPE picked on the confirm screen (standalone only — a set-linked recording uses the
     * RPE logged on the set). Sent with the Coach summary. */
    val rpe: Float? = null,
    val errorMessage: String? = null,
    val analysis: BarPathAnalysis? = null,
    /** Per-rep results for a multi-rep set (empty for a single-rep clip, where [analysis] is used). */
    val repResults: List<RepResult> = emptyList(),
    /** How far the numbers can be trusted (camera shift, rejected frames, inliers in the lift window). */
    val confidence: MeasurementConfidence? = null,
    /** The ROM is far from what's known for this lift (the outline may be on the wrong plate). */
    val romWarning: RomWarning? = null,
    /** FIX_SCALE: the numbers are being worked out again. */
    val isFixingScale: Boolean = false,
    /** A weight is known for this analysis (power needs it). */
    val hasWeight: Boolean = false,
    val trackedSamples: List<BarPathSample> = emptyList(),
    // Per-frame path + video dimensions for the (ephemeral, in-session) replay overlay.
    val trackedFrames: List<TrackedFrame> = emptyList(),
    val videoWidthPx: Int = 0,
    val videoHeightPx: Int = 0,
    val showReplay: Boolean = false,
    val isSaved: Boolean = false,
    /** The save finished — the screen closes (handing [workoutLink] to the workout first). */
    val saveFinished: Boolean = false,
    /** Set type chosen on the confirm screen (prefilled from the set). */
    val setType: SetType = SetType.WORK,
    /** Gallery videos of squat, bench and deadlift: the styles to choose from and the choice (a style id,
     * [LiftStyle.AUTO_ID] or [LiftStyle.NONE_ID]). */
    val liftStyles: List<LiftStyle> = emptyList(),
    val styleChoice: Long = LiftStyle.AUTO_ID,
    /** The set is a weight PR for its rep count or an estimated-1RM PR. */
    val isPr: Boolean = false,
    /** (reps in the video, reps on the logged set) when they differ — asks to update the set. */
    val repMismatch: Pair<Int, Int>? = null,
    /** Opened from a set's thumbnail (a saved result): nothing to save. */
    val isReopened: Boolean = false,
    /** Original-video time of the playing file's t = 0 (saved clips keep only the trimmed part). */
    val timeOffsetMs: Long = 0L,
    /** Active workout: the analysis saved for the set (handed back to the workout screen). */
    val workoutLink: WorkoutAnalysisLink? = null,
    /** Active workout: the user accepted the video's rep count for the set. */
    val workoutRepsUpdate: WorkoutRepsUpdate? = null,
    /** True while importing/reading the video before the calibration frame is ready — the
     * recording/picker UI otherwise gives no feedback during this gap. */
    val isPreparingVideo: Boolean = false,
    /** The video came from the gallery, not from the in-app camera. */
    val isImportedVideo: Boolean = false,
    /** Analysis progress: frames tracked / frames in the video (0 = unknown). */
    val framesProcessed: Int = 0,
    val framesTotal: Int = 0,
    /** Live analysis screen (mirrored from the tracking runner). */
    val livePath: List<LivePathPoint> = emptyList(),
    val magnifier: LiveTrackEvent.Magnifier? = null,
    val currentlyLost: Boolean = false,
    val currentPoint: LivePathPoint? = null,
    /** Non-null while tracking waits for a new tap on this frame (the plate was lost). */
    val lostFrame: Bitmap? = null,
    /** Set once tracking is done and the reps/metrics are being computed. */
    val analysisPhase: AnalysisPhase? = null,
    val gyroTimeline: GyroTimeline? = null,
    val gravityTimeline: GravityTimeline? = null,
    val focalMm: Double = 0.0,
    val sensorWidthMm: Double = 0.0,
    val videoStartUptimeNs: Long = 0L,
    /** Coach-tier rep summaries by rep index. A rep missing here shows no card — the summary is
     * optional and nothing else on the results screen depends on it. */
    val coachSummaries: Map<Int, String> = emptyMap(),
    /** Speed loss over the set (0..1, 2+ reps). */
    val velocityLoss: Double? = null,
    /** Target speed loss for this lift, percent. */
    val velocityLossTargetPct: Int = DEFAULT_VELOCITY_LOSS_TARGET_PCT,
    /** The set passed the target — "Speed loss 21% — end the set?" (dismissable). */
    val velocityLossAlert: Boolean = false,
    /** "+0.03 m/s vs 14 Dec": rep 1 against the last set of this lift at the same weight. */
    val changeVsLastTime: String? = null,
    /** Coach tier: the "GET COACH SUMMARY" button is shown (nothing is sent until it's tapped). */
    val isCoach: Boolean = false,
    /** A Coach summary request is on its way. */
    val coachSummaryLoading: Boolean = false,
    /** Building the tracking-problem report zip. */
    val isBuildingReport: Boolean = false,
    /** The "Save video" page; null = closed. */
    val postVideo: PostVideoState? = null,
    /** Duo mode "compare with…" picker. */
    val showDuoPicker: Boolean = false,
    val duoCandidates: List<DuoCandidate> = emptyList(),
    /** Other saved sets can be compared only once this analysis is saved. */
    val duoCanCompareOthers: Boolean = false,
)

/** The trim range in µs for the tracker / Room (end = Long.MAX_VALUE when the length is unknown). */
internal fun BarPathCaptureUiState.trimStartUs(): Long = trimStartMs * 1000
internal fun BarPathCaptureUiState.trimEndUs(): Long = if (trimEndMs > 0) trimEndMs * 1000 else Long.MAX_VALUE

/** How the phone was held at [atMs] of an in-app recording; null for a gallery video or without the sensor. */
internal fun BarPathCaptureUiState.phoneLeanAt(atMs: Long): PhoneTilt? =
    if (isImportedVideo || videoStartUptimeNs == 0L) null else gravityTimeline?.tiltAt(videoStartUptimeNs + atMs * 1_000_000)

/** The plate size typed or picked (cm); null when it isn't a number. */
internal fun BarPathCaptureUiState.plateCm(): Double? = plateDiameterCm.replace(',', '.').toDoubleOrNull()

/** What's missing before the outline can set the scale; null = ready. */
internal fun BarPathCaptureUiState.scaleError(): String? {
    val cm = plateCm()
    return when {
        scaleCircle == null || scaleCircle.diameterVideo <= 0f -> "Drag the circle's edge onto the plate's rim to set the scale."
        cm == null || cm !in 10.0..60.0 -> "Enter the plate diameter in cm (10–60; 45 for 20/25 kg plates)."
        else -> null
    }
}
