package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import com.zudon.app.domain.model.BarPathAnalysis
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.DuoCandidate
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.domain.model.PendingClip
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TrackedFrame
import com.zudon.app.domain.util.PrKind
import com.zudon.app.domain.util.RomWarning
import com.zudon.app.domain.util.DEFAULT_VELOCITY_LOSS_TARGET_PCT
import com.zudon.app.domain.util.FilterTable
import com.zudon.app.domain.util.CameraInUse
import com.zudon.app.domain.util.GravityTimeline
import com.zudon.app.domain.util.GyroTimeline
import com.zudon.app.domain.util.PhoneTilt
import com.zudon.app.domain.util.MeasurementConfidence
import com.zudon.app.domain.util.PlateTiltCalculator
import com.zudon.app.util.barpath.LiveTrackEvent
import com.zudon.app.util.barpath.PlateOutline
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * RECORDING → TRIM (pick the part of the video to analyse) → PLAYER (pause, tap the plate) → PROCESSING (the plate is
 * followed through the clip, then its size is checked) → SCALE (the three pictures, plate size, weight) → PROCESSING
 * (only the numbers) → RESULTS. RESULTS → FIX_SCALE → RESULTS corrects the plate of a result.
 * Pull-ups, chin-ups and dips ([FilmKind.isBody]): PLAYER (pause with straight arms) → TAPS (hand or wrist, shoulder, belt) → PROCESSING
 * (the belt is followed) → BODY_CHECK (arm length, weight) → PROCESSING → RESULTS.
 */
/** FILMED = the choices after STOP, only for a set of the running workout. */
enum class CaptureStep { RECORDING, FILMED, TRIM, PLAYER, TAPS, PROCESSING, SCALE, BODY_CHECK, RESULTS, FIX_SCALE, ERROR }

data class TapPoint(val xPx: Float, val yPx: Float)

/** Handed back to the active workout: [analysisId] belongs to set [setIndex] of [exerciseId]. */
data class WorkoutAnalysisLink(val exerciseId: Int, val setIndex: Int, val analysisId: Long, val setType: SetType,
    /** The kept video it was worked out from: it can go now. */
    val clipFile: String? = null
)

/** Handed back to the active workout: set [setIndex] of [exerciseId] now has [reps] reps. */
data class WorkoutRepsUpdate(val exerciseId: Int, val setIndex: Int, val reps: Int)

/** After tracking: what the live analysis screen says is happening. */
enum class AnalysisPhase { FINDING_REPS, CALCULATING }

/** A plate outline in video px, as the user drags it: [diameterVideo] is the axis nearest to horizontal, [heightVideo] the
 * other one, both turned by [rotationDeg]. A plate seen at an angle is an ellipse whose LONGEST axis is its true size.
 * [angleTrusted] = enough of the edge was visible to read the camera angle from it. */
data class PlateSelectionUi(
    val centerXVideo: Float,
    val centerYVideo: Float,
    val diameterVideo: Float,
    val heightVideo: Float = diameterVideo,
    val rotationDeg: Float = 0f,
    val angleTrusted: Boolean = false,
) {
    /** The true plate diameter in video px: sets the scale. */
    val longestVideo: Float get() = maxOf(diameterVideo, heightVideo)

    /** Camera angle to the plate; null = square on, or not known. */
    val tilt: PlateTilt?
        get() = if (angleTrusted) PlateTiltCalculator.compute(diameterVideo.toDouble(), heightVideo.toDouble(), rotationDeg.toDouble()) else null

    fun toOutline() = PlateOutline(
        centerXVideo.toDouble(), centerYVideo.toDouble(), diameterVideo / 2.0, heightVideo / 2.0, Math.toRadians(rotationDeg.toDouble())
    )
}

/** The found outline, with the axis nearest to horizontal as its width. */
internal fun PlateOutline.toSelection(angleTrusted: Boolean = false): PlateSelectionUi {
    val aIsWidth = cos(rotation) * cos(rotation) >= sin(rotation) * sin(rotation)
    val widthTurn = Math.toDegrees(if (aIsWidth) rotation else rotation + Math.PI / 2)
    return PlateSelectionUi(
        x.toFloat(), y.toFloat(), (2 * if (aIsWidth) a else b).toFloat(), (2 * if (aIsWidth) b else a).toFloat(),
        // Turned by half a turn an outline is the same one.
        rotationDeg = (widthTurn - 180.0 * Math.round(widthTurn / 180.0)).toFloat(), angleTrusted = angleTrusted
    )
}

/** "Camera ≈ 18° off square" */
internal fun tiltLabel(angleDeg: Double): String = "Camera ≈ ${angleDeg.roundToInt()}° off square"

/** Where the plate was tapped and at what playback time. */
data class PlateMark(
    val tap: TapPoint, val atMs: Long,
    /** How the phone was held on this frame (in-app recordings only). */
    val phoneLean: PhoneTilt? = null,
)

/** One rep of a set: its 1-based number + the analysis and per-frame path over that rep's concentric. */
data class RepResult(val index: Int, val analysis: BarPathAnalysis, val trackedFrames: List<TrackedFrame>)

data class BarPathCaptureUiState(
    val step: CaptureStep = CaptureStep.RECORDING,
    /** The set of the running workout this video is for; null = the video isn't from there. */
    val workoutSet: WorkoutSetUi? = null,
    /** What sets the scale and what is followed; null while it's being read. */
    val filmKind: FilmKind? = null,
    /** Body lifts: the picture is being read. */
    val isReadingPicture: Boolean = false,
    /** Body lifts: the still picture with the taps, until another video or part of it. */
    val bodyTaps: BodyTaps? = null,
    /** Body lifts: what the scale is worked out with. */
    val bodyCheck: BodyCheckUi = BodyCheckUi(),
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
    /** The tap (0 or 1) the video is being / was tracked from. The track itself lives in the app-scoped runner. */
    val currentMarks: List<PlateMark> = emptyList(),
    /** PLAYER: the plate at the tap is being looked for. */
    val isFindingPlate: Boolean = false,
    /** PROCESSING: the plate that is followed, on [calibrationFrame] (video px). */
    val followedOutline: PlateOutline? = null,
    /** The biggest plate is being looked for: after tracking, and after a change on the check screen. */
    val isCheckingPlate: Boolean = false,
    /** SCALE and FIX_SCALE: the plate on the pictures. It sets the scale. */
    val plateCheck: PlateCheckUi? = null,
    /** The bar is in front of the body: the sideways path is "in" and "out", else left and right of the picture. */
    val isBarInFront: Boolean = false,
    /** Which way the lifter faces in the video: what is in and what is out ([isBarInFront]). */
    val lifterFacesRight: Boolean = true,
    /** Bar-path overlay / rep card coloured by speed (true) or one colour. Saved in DataStore. */
    val pathColorBySpeed: Boolean = true,
    /** RESULTS — "Deadlift · Set 2/4 · Work · 250 kg × 1" (bottom-left of the video). */
    val resultLabel: String? = null,
    /** Real plate diameter (cm); prefilled from the last saved value. */
    val plateDiameterCm: String = "45",
    /** "1 px = 1.2 mm" — the scale the numbers were computed with (results debug line). */
    val scaleLabel: String? = null,
    /** The same scale; 0 = not known. */
    val metersPerPixel: Double = 0.0,
    /** Name of the lift; null while it's being read. Not used for a set of the running workout. */
    val liftName: String? = null,
    /** The exercise is being changed; Save and Back wait. */
    val isChangingLift: Boolean = false,
    /** RESULTS: what the change of the exercise did, until the user taps OK. */
    val liftNotice: String? = null,
    /** Asks which sets of the workout move to the other exercise. */
    val liftQuestion: LiftQuestion? = null,
    /** A video of the running workout: its exercise can be changed when the workout is finished. */
    val isInRunningWorkout: Boolean = false,
    /** FILMED: the video that was just recorded. */
    val filmed: FilmedUi? = null,
    /** It's being moved, and Back waits. */
    val isKeepingClip: Boolean = false,
    val weightKgInput: String = "",
    /** Optional RPE picked on the confirm screen (standalone only — a set-linked recording uses the
     * RPE logged on the set). Sent with the Coach summary. */
    val rpe: Float? = null,
    val errorMessage: String? = null,
    val analysis: BarPathAnalysis? = null,
    /** The rep card while its picture is being made. */
    val repCard: RepCardData? = null,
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
    /** Debug app only: today's filter next to other ones. */
    val filterTable: FilterTable? = null,
    // Per-frame path + video dimensions for the (ephemeral, in-session) replay overlay.
    val trackedFrames: List<TrackedFrame> = emptyList(),
    val videoWidthPx: Int = 0,
    val videoHeightPx: Int = 0,
    val showReplay: Boolean = false,
    val isSaved: Boolean = false,
    /** The save finished — the screen closes (handing [workoutLink] to the workout first). */
    val saveFinished: Boolean = false,
    /** Saved, opened from Home, and there are more videos to analyse. */
    val nextClip: NextClip? = null,
    /** Set type chosen on the confirm screen (prefilled from the set). */
    val setType: SetType = SetType.WORK,
    /** Gallery videos of squat, bench and deadlift: the styles to choose from and the choice (a style id,
     * [LiftStyle.AUTO_ID] or [LiftStyle.NONE_ID]). */
    val liftStyles: List<LiftStyle> = emptyList(),
    val styleChoice: Long = LiftStyle.AUTO_ID,
    val isPr: Boolean = false,
    /** Which PR; null with [isPr] = a saved video whose set is no PR by today's rule or sets. */
    val prKind: PrKind? = null,
    /** (reps in the video, reps on the logged set) when they differ — asks to update the set. */
    val repMismatch: Pair<Int, Int>? = null,
    /** Opened from a set's thumbnail (a saved result): nothing to save. */
    val isReopened: Boolean = false,
    /** A saved result from a backup: only the numbers of its best rep are on this phone. [videoPath] is null then. */
    val isVideoMissing: Boolean = false,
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
    /** What a frame took, by stage (for the tracking report); empty for a saved result. */
    val msPerFrame: Map<String, Double> = emptyMap(),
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
    /** Lens, size and frame rate of an in-app recording; null for a gallery video or a saved result. */
    val recordedWith: CameraInUse? = null,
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
    /** Where the user put the numbers on the video; null = the automatic place. */
    val movedNumbers: MovedNumbers? = null,
    /** Duo mode "compare with…" picker. */
    val showDuoPicker: Boolean = false,
    val duoCandidates: List<DuoCandidate> = emptyList(),
    /** Other saved sets can be compared only once this analysis is saved. */
    val duoCanCompareOthers: Boolean = false,
)

/** The trim range in µs for the tracker / Room (end = Long.MAX_VALUE when the length is unknown). */
internal fun BarPathCaptureUiState.trimStartUs(): Long = trimStartMs * 1000
internal fun BarPathCaptureUiState.trimEndUs(): Long = if (trimEndMs > 0) trimEndMs * 1000 else Long.MAX_VALUE

/** Without the numbers, for a step before the result. The video, the plate and what the user typed stay. */
internal fun BarPathCaptureUiState.withoutResult() = copy(
    repResults = emptyList(), analysis = null, trackedFrames = emptyList(), trackedSamples = emptyList(), filterTable = null, confidence = null, romWarning = null,
    resultLabel = null, liftNotice = null, repMismatch = null, velocityLossAlert = false, errorMessage = null
)

/** How the phone was held at [atMs] of an in-app recording; null for a gallery video or without the sensor. */
internal fun BarPathCaptureUiState.phoneLeanAt(atMs: Long): PhoneTilt? =
    if (isImportedVideo || videoStartUptimeNs == 0L) null else gravityTimeline?.tiltAt(videoStartUptimeNs + atMs * 1_000_000)

/** The plate size typed or picked (cm); null when it isn't a number. */
internal fun BarPathCaptureUiState.plateCm(): Double? = plateDiameterCm.replace(',', '.').toDoubleOrNull()

/** Half the biggest plate in the video (video px); null = the arm gave the scale, or it isn't known. */
internal fun BarPathCaptureUiState.plateRadiusPx(): Double? {
    val plateCm = plateCm() ?: return null
    return if (metersPerPixel <= 0.0 || trackedSamples.firstOrNull()?.ruler != null) null else plateCm / 100 / metersPerPixel / 2
}

/** Where the user put the numbers on this video; null = the automatic place. */
internal val BarPathCaptureUiState.numbersPlace: NumbersPlace? get() = movedNumbers?.takeIf { it.videoPath == videoPath }?.place

/** What's missing before the plate can set the scale; null = ready. */
internal fun BarPathCaptureUiState.scaleError(): String? {
    val cm = plateCm()
    return when {
        plateCheck == null || isCheckingPlate -> "Wait a moment, the plate is still being checked."
        cm == null || cm !in 10.0..60.0 -> "Enter the plate diameter in cm (10–60; 45 for 20/25 kg plates)."
        else -> null
    }
}

data class NextClip(val clip: PendingClip, /** How many there are, with this one. */ val left: Int)

/** The badge on a video; null = no PR. */
internal val BarPathCaptureUiState.prLabel: String? get() = if (isPr) prKind?.label ?: "PR" else null

/** Fill in the player state from the set runner when this ViewModel is fresh (navigated back into
 * a set in progress); keeps the ViewModel's own values when it already has them. */
internal fun BarPathCaptureUiState.restoredFrom(st: SetTrackState): BarPathCaptureUiState {
    if (st.videoPath == null) return this
    return copy(
        step = when {
            step != CaptureStep.RECORDING -> step
            st.tracking -> CaptureStep.PROCESSING
            else -> CaptureStep.PLAYER
        },
        videoPath = videoPath ?: st.videoPath,
        trimStartMs = if (videoPath != null) trimStartMs else st.trimStartUs / 1000,
        trimEndMs = if (videoPath != null) trimEndMs else if (st.trimEndUs == Long.MAX_VALUE) 0L else st.trimEndUs / 1000,
        videoWidthPx = if (videoWidthPx > 0) videoWidthPx else st.videoWidthPx,
        videoHeightPx = if (videoHeightPx > 0) videoHeightPx else st.videoHeightPx
    )
}
