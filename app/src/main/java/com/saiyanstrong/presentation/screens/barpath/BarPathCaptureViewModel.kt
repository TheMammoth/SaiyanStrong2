package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.DuoCandidate
import com.saiyanstrong.domain.util.DEFAULT_VELOCITY_LOSS_TARGET_PCT
import com.saiyanstrong.domain.util.VelocityLoss
import com.saiyanstrong.util.SetAlertFeedback
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.TrackedFrame
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.AnalyzeBarPathUseCase
import com.saiyanstrong.domain.usecase.AnalyzeVideoSetUseCase
import com.saiyanstrong.util.barpath.PlateCircleDetector
import com.saiyanstrong.util.barpath.metersPerPixel
import com.saiyanstrong.util.barpath.scaleLabel
import com.saiyanstrong.domain.util.GyroTimeline
import com.saiyanstrong.domain.util.LiftPhase
import com.saiyanstrong.domain.util.LockOnTracker
import com.saiyanstrong.domain.util.ReticleState
import com.saiyanstrong.util.SessionShareImageSaver
import com.saiyanstrong.util.barpath.BarPathFrameTracker
import com.saiyanstrong.util.barpath.BarPathVideoImporter
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.usecase.CheckSetPrUseCase
import com.saiyanstrong.domain.usecase.CreateVideoAnalysisSetUseCase
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.util.MeasurementConfidenceCalculator
import com.saiyanstrong.util.barpath.LiveFrameResult
import com.saiyanstrong.util.barpath.LiveTrackEvent
import com.saiyanstrong.util.barpath.MarkerColorProfile
import com.saiyanstrong.util.barpath.VitBarTrackerSupport
import com.saiyanstrong.util.barpath.MotionEnergyScanner
import com.saiyanstrong.util.barpath.VideoTimelineThumbnails
import com.saiyanstrong.domain.util.AutoTrimDetector
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.saiyanstrong.domain.model.CoachSummaryRequest
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.usecase.GetCoachSummaryUseCase
import kotlin.math.hypot

/**
 * RECORDING → TRIM (pick the part of the video to analyse) → PLAYER (video plays immediately; scrub + tap the bar to mark it, marker tracks live
 * from that point as playback loops) → optionally SCALE (tap plate edges + weight) → PROCESSING
 * (analyze the already-tracked samples) → RESULTS. Tracking streams in the background from the mark
 * time; those samples are reused by the analysis, so getting numbers never re-tracks.
 */
enum class CaptureStep { RECORDING, TRIM, PLAYER, PROCESSING, SCALE, RESULTS, ERROR }

data class TapPoint(val xPx: Float, val yPx: Float)

/** Handed back to the active workout: [analysisId] belongs to set [setIndex] of [exerciseId]. */
data class WorkoutAnalysisLink(val exerciseId: Int, val setIndex: Int, val analysisId: Long, val setType: SetType)

/** Handed back to the active workout: set [setIndex] of [exerciseId] now has [reps] reps. */
data class WorkoutRepsUpdate(val exerciseId: Int, val setIndex: Int, val reps: Int)

/** After tracking: what the live analysis screen says is happening. */
enum class AnalysisPhase { FINDING_REPS, CALCULATING }

/** The one-tap plate selection preview (centre + apparent diameter, full-res video px). */
/** A plate outline in video px: [diameterVideo] is the HORIZONTAL diameter (the true size, used for the
 * scale); [heightVideo] the vertical one — a plate seen from above or below the bar is an ellipse. */
data class PlateSelectionUi(
    val centerXVideo: Float,
    val centerYVideo: Float,
    val diameterVideo: Float,
    val heightVideo: Float = diameterVideo,
)

/** One of the two plate marks (bottom / top): where it was tapped, at what playback time, and the
 * selection outline it produced. */
data class PlateMark(val tap: TapPoint, val atMs: Long, val selection: PlateSelectionUi)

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
    val markerSamplePoint: TapPoint? = null,
    val colorProfile: MarkerColorProfile? = null,
    /** Playback time (ms) of the first (bottom) mark — used to extract the scale-step still. */
    val markMs: Long? = null,
    /** SCALE step: the plate circle on the reference frame (rep 1's bottom tap), draggable to fix. Its
     * diameter is the plate's HORIZONTAL diameter in video px. */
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
    /** Duo mode "compare with…" picker. */
    val showDuoPicker: Boolean = false,
    val duoCandidates: List<DuoCandidate> = emptyList(),
    /** Other saved sets can be compared only once this analysis is saved. */
    val duoCanCompareOthers: Boolean = false,
)

/**
 * Orchestrates the whole record → calibrate → track → analyze → save flow. MVP scope: one rep
 * per recording (the whole clip is treated as a single concentric phase) — automatic multi-rep
 * segmentation is a documented future enhancement, not built here (see SPEC.md §8).
 */
@HiltViewModel
class BarPathCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val barPathFrameTracker: BarPathFrameTracker,
    private val barPathVideoImporter: BarPathVideoImporter,
    private val analyzeBarPathUseCase: AnalyzeBarPathUseCase,
    private val barPathRepository: BarPathRepository,
    private val userRepository: UserRepository,
    private val exerciseRepository: ExerciseRepository,
    private val sessionShareImageSaver: SessionShareImageSaver,
    private val trackingRunner: BarPathTrackingRunner,
    private val plateCircleDetector: PlateCircleDetector,
    private val analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
    private val sessionRepository: SessionRepository,
    private val getCoachSummaryUseCase: GetCoachSummaryUseCase,
    private val motionEnergyScanner: MotionEnergyScanner,
    private val timelineThumbnails: VideoTimelineThumbnails,
    private val resultStore: BarPathResultStore,
    private val createVideoAnalysisSetUseCase: CreateVideoAnalysisSetUseCase,
    private val checkSetPrUseCase: CheckSetPrUseCase,
    private val duoSource: DuoSource,
    private val setAlertFeedback: SetAlertFeedback,
    private val trackingReportBuilder: com.saiyanstrong.util.barpath.TrackingReportBuilder,
    private val isCoachUseCase: com.saiyanstrong.domain.usecase.IsCoachUseCase,
    private val liftStyleRepository: com.saiyanstrong.domain.repository.LiftStyleRepository,
) : ViewModel() {

    private var thumbnailJob: Job? = null
    private var autoTrimJob: Job? = null

    /** The trim range in µs for the tracker / Room (end = Long.MAX_VALUE when the length is unknown). */
    private fun BarPathCaptureUiState.trimStartUs(): Long = trimStartMs * 1000
    private fun BarPathCaptureUiState.trimEndUs(): Long = if (trimEndMs > 0) trimEndMs * 1000 else Long.MAX_VALUE

    private fun applyTrackState(st: SetTrackState) {
        _uiState.update { base ->
            base.restoredFrom(st).copy(
                framesProcessed = st.framesProcessed,
                framesTotal = st.framesTotal,
                livePath = st.livePath,
                magnifier = st.magnifier,
                currentlyLost = st.currentlyLost,
                currentPoint = st.currentPoint,
                lostFrame = st.lostFrame
            )
        }
        val current = _uiState.value
        // Fresh ViewModel restored onto a finished track: straight to the confirm screen.
        if (!st.tracking && st.samples.size >= 2 && current.step == CaptureStep.PLAYER && current.currentMarks.isEmpty()) {
            showConfirm(st.mark)
            return
        }
        if (st.tracking || current.step != CaptureStep.PROCESSING) return
        val request = pendingAnalysis
        pendingAnalysis = null
        when {
            request != null && st.samples.size >= 2 -> runAnalysis(request, st.samples)
            // Tracking failed: back to the confirm screen with the reason.
            st.failedMessage != null -> _uiState.update { it.copy(step = CaptureStep.SCALE, errorMessage = st.failedMessage) }
            // Restored after the ViewModel was recreated mid-analysis: confirm again (no re-track).
            st.samples.size >= 2 -> showConfirm(st.mark)
        }
    }

    /** ANALYZE parameters, waiting for the tracking pass to finish. ViewModel-only: lost (and asked
     * again on the confirm screen) if the ViewModel is recreated mid-analysis. */
    private data class AnalysisRequest(val metersPerPixel: Double, val massKg: Double)
    private var pendingAnalysis: AnalysisRequest? = null
    /** Load (kg) of the current results — sent with a Coach summary request. */
    private var resultsMassKg: Double = 0.0
    /** Scale of the analysis on screen (for the debug CSV export). */
    private var resultsMetersPerPixel: Double = 0.0
    /** A reopened analysis' save time ("vs last time" looks only at earlier sets). */
    private var openedCreatedAtMs: Long = Long.MAX_VALUE
    /** Rep indices with a Coach summary request in flight (or already failed this session). */
    private val coachSummaryRequested = mutableSetOf<Int>()

    /** CONFIRM screen for [mark]: its frame, the plate circle (draggable), diameter + weight. */
    private fun showConfirm(mark: PlateMark?) {
        val videoPath = _uiState.value.videoPath ?: return
        mark ?: return
        _uiState.update {
            it.copy(step = CaptureStep.SCALE, scaleCircle = it.scaleCircle ?: mark.selection, currentMarks = listOf(mark), markMs = mark.atMs)
        }
        if (_uiState.value.calibrationFrame != null) return
        viewModelScope.launch(Dispatchers.Default) {
            val frame = runCatching { barPathFrameTracker.extractFrameAt(videoPath, mark.atMs) }.getOrNull()
            _uiState.update { it.copy(calibrationFrame = frame) }
        }
    }

    /** Fill in the player state from the set runner when this ViewModel is fresh (navigated back into
     * a set in progress); keeps the ViewModel's own values when it already has them. */
    private fun BarPathCaptureUiState.restoredFrom(st: SetTrackState): BarPathCaptureUiState {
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
            videoHeightPx = if (videoHeightPx > 0) videoHeightPx else st.videoHeightPx,
            markMs = markMs ?: st.mark?.atMs
        )
    }

    /** The lift; for a reopened result it comes from the saved analysis. */
    private var exerciseId: Int = savedStateHandle.get<Int>("exerciseId") ?: -1
    private val setLogId: Long = savedStateHandle.get<Long>("setLogId") ?: -1L
    /** Weight and reps of the set the analysis belongs to (route args, or read from the logged set). */
    private var knownWeightKg: Double = (savedStateHandle.get<Float>("weightKg") ?: -1f).toDouble()
    private var knownReps: Int = savedStateHandle.get<Int>("reps") ?: -1
    private var knownRpe: Float? = savedStateHandle.get<Float>("rpe")?.takeIf { it > 0f }
    /** Route: a style id, "no style" or "by reps". For a set that exists it's that set's own style. */
    private val routeStyleId: Long = savedStateHandle.get<Long>("styleId") ?: LiftStyle.AUTO_ID
    private var knownStyleId: Long? = routeStyleId.takeIf { it > 0L }
    /** Active workout: index of the (not yet saved) set in its exercise. */
    private val workoutSetIndex: Int = savedStateHandle.get<Int>("setIndex") ?: -1
    private val openAnalysisId: Long = savedStateHandle.get<Long>("analysisId") ?: -1L
    private val initialSetType: SetType = SetType.fromName(savedStateHandle.get<String>("setType"))
    /** "Set n/N" on the result label. Workout: the set being recorded is the exercise's last one. */
    private var setNumber: Int = if (workoutSetIndex >= 0) workoutSetIndex + 1 else 1
    private var setCount: Int = if (workoutSetIndex >= 0) workoutSetIndex + 1 else 1
    /** Id of the saved analysis (reopened, or after SAVE) — what DELETE removes. */
    private var savedAnalysisId: Long = openAnalysisId

    /** From a set in the active workout (the set isn't in the database until the workout is saved). */
    val isWorkoutSet: Boolean = workoutSetIndex >= 0
    /** From a saved set (History). */
    private val isLoggedSet: Boolean = setLogId > 0L && !isWorkoutSet
    /** Opening a saved result. */
    val isReopen: Boolean = openAnalysisId > 0L
    /** Opened by a long-press on a set's thumbnail: show the Duo picker once the result is ready. */
    private var openDuoOnResult: Boolean = savedStateHandle.get<Boolean>("duo") ?: false

    /** No set yet — a gallery video from the Home card. Saving creates its set. */
    val isStandalone: Boolean = !isWorkoutSet && !isLoggedSet && !isReopen

    private val _uiState = MutableStateFlow(BarPathCaptureUiState())
    val uiState: StateFlow<BarPathCaptureUiState> = _uiState.asStateFlow()

    /** The marker color profile "trained" during the pre-record calibration step (SPEC.md). Kept
     * separate from the ephemeral per-video [BarPathCaptureUiState.colorProfile] so it survives the
     * record→player transition (loadVideo resets that). Null for the gallery-import path (no live
     * camera to calibrate) — that path falls back to sampling color from the tapped frame. */
    @Volatile
    private var calibratedProfile: MarkerColorProfile? = null

    /** Called when the pre-record calibration locks a marker color under the user's real lighting. */
    fun onMarkerCalibrated(profile: MarkerColorProfile) {
        calibratedProfile = profile
    }

    val tipsDismissed: StateFlow<Boolean> = userRepository.getBarPathTipsDismissed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onDismissTips() {
        viewModelScope.launch { userRepository.setBarPathTipsDismissed(true) }
    }

    /** Null = user hasn't explicitly chosen — the screen defaults this to "on if supported." */
    val highSpeedModeEnabled: StateFlow<Boolean?> = userRepository.getHighSpeedModeEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onHighSpeedModeChanged(enabled: Boolean) {
        viewModelScope.launch { userRepository.setHighSpeedModeEnabled(enabled) }
    }

    // ── Live analysis loop (slice 1) ────────────────────────────────────────────
    // Fed per-frame from BarPathLiveAnalyzer during recording. The velocity is uncalibrated
    // (no pixels-per-meter until post-record calibration) — a relative speed, not true m/s.
    private val _liveTracking = MutableStateFlow(false)
    val liveTracking: StateFlow<Boolean> = _liveTracking.asStateFlow()

    private val _liveVelocity = MutableStateFlow(0f)
    val liveVelocity: StateFlow<Float> = _liveVelocity.asStateFlow()

    private val _livePhase = MutableStateFlow(LiftPhase.IDLE)
    val livePhase: StateFlow<LiftPhase> = _livePhase.asStateFlow()

    private val _liveColorProfile = MutableStateFlow<MarkerColorProfile?>(null)
    val liveColorProfile: StateFlow<MarkerColorProfile?> = _liveColorProfile.asStateFlow()

    /** True once a live tap-to-sample has locked onto a marker color; drives the RE-TAP button
     * and gates further taps (avoids an accidental re-sample mid-recording). */
    private val _liveColorLockedOn = MutableStateFlow(false)
    val liveColorLockedOn: StateFlow<Boolean> = _liveColorLockedOn.asStateFlow()

    /** The gyroscope reading at the moment of the tap that produced [liveColorProfile] — kept for
     * the capture session so "was the phone stable when this was sampled?" can be correlated with
     * tracking quality afterward. NOTE: in-memory only, cleared on RE-TAP/process death — this is
     * NOT written to Room. True cross-session correlation would need a persisted column; out of
     * scope here (the color profile itself isn't persisted either — it only configures the live
     * tracker at runtime, so persisting just the stability reading without it would be a half
     * measure). Also logged via Log.i("BarPathColorSample", ...) in BarPathLiveAnalyzer for
     * immediate logcat inspection. */
    private val _liveColorSampleAngularVelocity = MutableStateFlow<Float?>(null)
    val liveColorSampleAngularVelocity: StateFlow<Float?> = _liveColorSampleAngularVelocity.asStateFlow()

    // ── Lock-on reticle (post-tap, pre-lift) ────────────────────────────────────
    // Distinct from LiftPhase: this is a detection-QUALITY axis ("is the blob real and stable?"),
    // driven by LockOnTracker, not the rep-TIMING axis LiftPhaseDetector already owns. Only
    // meaningful once liveColorLockedOn is true — before a tap there's no profile to detect
    // against, so lockOnTracker isn't fed at all pre-tap.
    private val lockOnTracker = LockOnTracker()

    private val _reticleState = MutableStateFlow(ReticleState.SEARCHING)
    val reticleState: StateFlow<ReticleState> = _reticleState.asStateFlow()

    private val _reticleConfidence = MutableStateFlow(0f)
    val reticleConfidence: StateFlow<Float> = _reticleConfidence.asStateFlow()

    /** The live marker's position in analysis-frame pixel space, plus that frame's own
     * dimensions — the UI turns this into a 0..1 fraction before scaling onto the preview box.
     * Null whenever the marker isn't currently detected (SEARCHING, or a within-tolerance miss
     * while LOCKED — the UI keeps drawing at the last known position rather than snapping to 0,0). */
    data class LiveMarkerFrame(
        val xPx: Float,
        val yPx: Float,
        val diameterPx: Float,
        val frameWidthPx: Int,
        val frameHeightPx: Int
    )

    private val _liveMarkerFrame = MutableStateFlow<LiveMarkerFrame?>(null)
    val liveMarkerFrame: StateFlow<LiveMarkerFrame?> = _liveMarkerFrame.asStateFlow()

    /** One-shot signal: lock was held, then lost for 10+ consecutive frames. Sticky until the
     * user acknowledges it via RE-TAP (which also calls [onRetapColor], clearing this). */
    private val _lockLost = MutableStateFlow(false)
    val lockLost: StateFlow<Boolean> = _lockLost.asStateFlow()

    /** Called on the analyzer's background thread — MutableStateFlow.value is safe cross-thread. */
    fun onLiveResult(result: LiveFrameResult) {
        _liveTracking.value = result.markerDetected
        _liveVelocity.value = result.smoothedVelocityMps
        _livePhase.value = result.phase
        result.sampledColorProfile?.let {
            _liveColorProfile.value = it
            _liveColorLockedOn.value = true
            _liveColorSampleAngularVelocity.value = result.sampledAngularVelocityMagnitude
            lockOnTracker.reset()
            _reticleState.value = ReticleState.SEARCHING
            _reticleConfidence.value = 0f
            _lockLost.value = false
        }
        if (_liveColorLockedOn.value) {
            val update = lockOnTracker.update(result.markerDetected, result.blobDiameterPx?.toDouble())
            _reticleState.value = update.state
            _reticleConfidence.value = update.confidence
            if (update.justLostLock) _lockLost.value = true
            if (result.markerDetected) {
                _liveMarkerFrame.value = LiveMarkerFrame(
                    result.xPx, result.yPx, result.blobDiameterPx ?: 0f,
                    result.frameWidthPx, result.frameHeightPx
                )
            }
            accumulateLiveRepFrame(result)
            if (result.repJustCompleted) {
                _currentRepSummary.value = summarizeCurrentRep()
                clearCurrentRepAccumulation()
            }
        }
    }

    /** RE-TAP pressed — re-arms the tap-catcher so the next tap samples a new color. */
    fun onRetapColor() {
        _liveColorLockedOn.value = false
        _liveColorSampleAngularVelocity.value = null
        _liveMarkerFrame.value = null
        _lockLost.value = false
        lockOnTracker.reset()
        _reticleState.value = ReticleState.SEARCHING
        _reticleConfidence.value = 0f
        clearCurrentRepAccumulation()
        _currentRepSummary.value = null
        _liveTrailPoints.value = emptyList()
    }

    // ── Continuous live rep session ──────────────────────────────────────────────
    // Auto-detects each subsequent rep once locked on, without requiring another tap — the
    // ColorProfile persists in BarPathLiveAnalyzer for the whole session already (Sprint 39/44);
    // LiftPhaseDetector already cycles COMPLETE->READY on its own (Sprint 40), so "next rep, no
    // retap" falls out of infrastructure that already existed. What's genuinely new here is
    // accumulating + summarizing each rep's live frames.
    //
    // DELIBERATE SCOPE (per explicit choice over the alternative of adding inline scale
    // calibration or a full segmented-recording pipeline): this is UNCALIBRATED. The live
    // analyzer has never had a real pixels-per-meter scale — that only ever comes from post-hoc
    // calibration on a completed recording. So a live rep's "velocity" here is a RELATIVE number,
    // not real m/s, and is deliberately NEVER written into BarPathAnalysis/bar_path_metrics
    // (Room) — that table's fields (peakVelocityMs, etc.) are real physical units consumed
    // elsewhere as real physics (ExerciseDetailScreen's "BAR SPEED" chart, RepCardGenerator's
    // share card). Writing fake numbers into real-labeled fields would silently corrupt those.
    // Instead, live-session reps are kept in-memory only, for this screen's lifetime.
    data class LiveRepSummary(
        val meanVelocityRel: Double,
        val peakVelocityRel: Double,
        val romPx: Double,
        val frames: List<TrackedFrame>
    )

    private val currentRepFrames = mutableListOf<TrackedFrame>()

    private val _currentRepSummary = MutableStateFlow<LiveRepSummary?>(null)
    val currentRepSummary: StateFlow<LiveRepSummary?> = _currentRepSummary.asStateFlow()

    /** In-memory only (see the scope note above) — cleared if the screen is left. */
    private val _liveSessionReps = MutableStateFlow<List<LiveRepSummary>>(emptyList())
    val liveSessionReps: StateFlow<List<LiveRepSummary>> = _liveSessionReps.asStateFlow()

    /** Screen-space trail points accumulated during MOVING, for [LiveTrailOverlay] — frozen (not
     * cleared) once the rep completes, per spec; cleared only on Save/Discard/RE-TAP. */
    data class TrailPoint(val xPx: Float, val yPx: Float, val velocityMps: Float)
    private val _liveTrailPoints = MutableStateFlow<List<TrailPoint>>(emptyList())
    val liveTrailPoints: StateFlow<List<TrailPoint>> = _liveTrailPoints.asStateFlow()

    private fun clearCurrentRepAccumulation() {
        currentRepFrames.clear()
    }

    /** Called from [onLiveResult] on every frame while MOVING, and once more on completion. */
    private fun accumulateLiveRepFrame(result: LiveFrameResult) {
        if (result.phase != LiftPhase.MOVING) return
        currentRepFrames.add(
            TrackedFrame(System.currentTimeMillis(), result.xPx.toDouble(), result.yPx.toDouble(), result.smoothedVelocityMps.toDouble())
        )
        _liveTrailPoints.update {
            it + TrailPoint(result.xPx, result.yPx, result.smoothedVelocityMps)
        }
    }

    /** Mean here matches the offline pipeline's convention (total displacement / total time, not
     * an average of instantaneous readings) — same formula shape as
     * [com.saiyanstrong.domain.usecase.AnalyzeBarPathUseCase], just unscaled (pixels, not meters,
     * since there's no live calibration — see the scope note above). */
    private fun summarizeCurrentRep(): LiveRepSummary? {
        val frames = currentRepFrames
        if (frames.size < 2) return null
        val first = frames.first(); val last = frames.last()
        val totalDisplacementPx = hypot(last.xPx - first.xPx, last.yPx - first.yPx)
        val totalTimeS = (last.timestampMs - first.timestampMs) / 1000.0
        val meanVelocityRel = if (totalTimeS > 0.0) totalDisplacementPx / totalTimeS else 0.0
        val peakVelocityRel = frames.maxOf { it.velocityMps } // velocityMps field reused for the relative reading
        val yValues = frames.map { it.yPx }
        val romPx = (yValues.maxOrNull() ?: 0.0) - (yValues.minOrNull() ?: 0.0)
        return LiveRepSummary(meanVelocityRel, peakVelocityRel, romPx, frames.toList())
    }

    /** User pressed SAVE on the rep summary card — keeps it in the in-memory session list (bumps
     * the rep counter) and clears the trail/summary so the next rep can begin. */
    fun onSaveRep() {
        _currentRepSummary.value?.let { summary -> _liveSessionReps.update { it + summary } }
        _currentRepSummary.value = null
        clearCurrentRepAccumulation()
        _liveTrailPoints.value = emptyList()
    }

    /** DISCARD — same cleanup as save, minus the append (rep doesn't count). */
    fun onDiscardRep() {
        _currentRepSummary.value = null
        clearCurrentRepAccumulation()
        _liveTrailPoints.value = emptyList()
    }

    /** SHARE on a live (uncalibrated) rep card is intentionally not wired to the real
     * RepCardGenerator/share pipeline — that path is built around real m/s numbers, and sharing a
     * card that visually claims real velocity for an uncalibrated relative reading would be
     * actively misleading. Surfaces an explanation instead of a silent no-op. */
    fun onShareLiveRep(onExplain: (String) -> Unit) {
        onExplain("Share is available after a full calibrated analysis (record + calibrate scale).")
    }

    /** "End Session" — stops the continuous live loop and clears session-scoped counters. Does
     * NOT navigate away (no such callback is wired into this screen today) or touch the separate
     * manual RECORD/STOP + offline-analysis flow, which remains fully independent of this mode. */
    fun onEndLiveSession() {
        onRetapColor()
        _liveSessionReps.value = emptyList()
    }

    fun onRecordingFinished(path: String?, gyroTimeline: GyroTimeline?, focalMm: Double, sensorWidthMm: Double, videoStartUptimeNs: Long, errorDetail: String? = null) {
        if (path == null) {
            val detail = errorDetail?.let { "\n($it)" } ?: ""
            _uiState.update {
                it.copy(
                    step = CaptureStep.ERROR,
                    errorMessage = "Recording failed — try again.$detail"
                )
            }
            return
        }
        _uiState.update { it.copy(
            gyroTimeline = gyroTimeline, 
            focalMm = focalMm, 
            sensorWidthMm = sensorWidthMm, 
            videoStartUptimeNs = videoStartUptimeNs
        ) }
        loadVideo(path, failureMessage = "Couldn't read the recorded video.")
    }

    fun onGalleryVideoPicked(uri: Uri) {
        _uiState.update { it.copy(isPreparingVideo = true) }
        viewModelScope.launch(Dispatchers.Default) {
            val path = barPathVideoImporter.importFromGallery(uri)
            if (path == null) {
                _uiState.update {
                    it.copy(step = CaptureStep.ERROR, isPreparingVideo = false, errorMessage = "Couldn't import that video — try again.")
                }
            } else {
                loadVideo(path, failureMessage = "Couldn't read the imported video.")
            }
        }
    }

    /** Read the video dimensions + length (fast metadata reads), then the TRIM step (the plate-tap
     * player directly when the length is unknown). The timeline strip loads in the background. */
    private fun loadVideo(path: String, failureMessage: String) {
        trackingRunner.clear() // a new video discards any previous (possibly restored) tracking pass
        thumbnailJob?.cancel()
        autoTrimJob?.cancel()
        _uiState.update { it.copy(isPreparingVideo = true) }
        viewModelScope.launch(Dispatchers.Default) {
            val (vw, vh) = runCatching { barPathFrameTracker.videoDimensions(path) }.getOrDefault(0 to 0)
            val durationMs = timelineThumbnails.durationMs(path)
            _uiState.update {
                if (vw > 0 && vh > 0) {
                    it.copy(
                        step = if (durationMs > 0) CaptureStep.TRIM else CaptureStep.PLAYER, videoPath = path,
                        videoWidthPx = vw, videoHeightPx = vh, isPreparingVideo = false,
                        videoDurationMs = durationMs, trimStartMs = 0L, trimEndMs = durationMs,
                        trimThumbnails = emptyList(), isAutoTrimming = false, autoTrimProgress = 0f, trimMessage = null,
                        markMs = null, colorProfile = null, markerSamplePoint = null,
                        currentMarks = emptyList()
                    )
                } else {
                    it.copy(step = CaptureStep.ERROR, isPreparingVideo = false, errorMessage = failureMessage)
                }
            }
            if (vw > 0 && vh > 0 && durationMs > 0) loadThumbnails(path, durationMs)
        }
    }

    private fun loadThumbnails(path: String, durationMs: Long) {
        thumbnailJob = viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                timelineThumbnails.extract(path, durationMs) { index, count, bitmap ->
                    _uiState.update { state ->
                        if (state.videoPath != path) return@update state
                        val slots = state.trimThumbnails.takeIf { it.size == count } ?: List(count) { null }
                        state.copy(trimThumbnails = slots.toMutableList().also { it[index] = bitmap })
                    }
                }
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
        }
    }

    /** TRIM — the user dragged a handle (ms). Keeps at least [MIN_TRIM_MS] between the handles. */
    fun onTrimRangeChanged(startMs: Long, endMs: Long) {
        _uiState.update { state ->
            val duration = state.videoDurationMs
            if (duration <= 0) return@update state
            val start = startMs.coerceIn(0L, (duration - MIN_TRIM_MS).coerceAtLeast(0L))
            val end = endMs.coerceIn((start + MIN_TRIM_MS).coerceAtMost(duration), duration)
            state.copy(trimStartMs = start, trimEndMs = end, trimMessage = null)
        }
    }

    /** TRIM — AUTO: quick low-res motion pass; suggests 1 s before the first big movement to 1 s after
     * the last one. Keeps the current range when no clear movement is found. */
    fun onAutoTrim() {
        val state = _uiState.value
        val path = state.videoPath ?: return
        if (state.isAutoTrimming) return
        autoTrimJob?.cancel()
        _uiState.update { it.copy(isAutoTrimming = true, autoTrimProgress = 0f, trimMessage = null) }
        autoTrimJob = viewModelScope.launch(Dispatchers.Default) {
            val durationUs = state.videoDurationMs * 1000
            val range = runCatching {
                val samples = motionEnergyScanner.scan(
                    path, state.videoWidthPx, state.videoHeightPx,
                    onProgress = { p -> _uiState.update { it.copy(autoTrimProgress = p) } },
                    durationUs = durationUs
                )
                AutoTrimDetector.suggest(samples, durationUs)
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
            _uiState.update {
                if (range != null) {
                    it.copy(
                        isAutoTrimming = false, trimStartMs = range.startUs / 1000,
                        trimEndMs = (range.endUs / 1000).coerceAtMost(it.videoDurationMs)
                    )
                } else {
                    it.copy(isAutoTrimming = false, trimMessage = "No clear movement found — set the range by hand.")
                }
            }
        }
    }

    /** TRIM → the plate-tap player (only frames inside the range). */
    fun onConfirmTrim() {
        autoTrimJob?.cancel()
        _uiState.update { it.copy(step = CaptureStep.PLAYER, isAutoTrimming = false, errorMessage = null) }
    }

    /** PLAYER → back to TRIM to change the range. */
    fun onBackToTrim() {
        if (_uiState.value.videoDurationMs <= 0) return
        trackingRunner.clear()
        _uiState.update { it.copy(step = CaptureStep.TRIM, errorMessage = null, currentMarks = emptyList()) }
    }

    fun onWeightKgChanged(kg: String) {
        _uiState.update { it.copy(weightKgInput = kg) }
    }

    /** Confirm screen — RPE for this video (null = none). */
    fun onRpeChanged(rpe: Float?) {
        _uiState.update { it.copy(rpe = rpe) }
    }

    /**
     * PLAYER — the user paused on a frame with the bar still on the floor and tapped the plate hub
     * at ([videoX],[videoY]) (full-res video px) at playback time [atMs]. Finds the plate around the
     * tap (Hough) and opens the CONFIRM screen (circle + diameter + weight). Nothing is tracked until
     * the user confirms (ANALYZE).
     */
    fun onSegmentTap(videoX: Float, videoY: Float, tappedAtMs: Long) {
        val videoPath = _uiState.value.videoPath ?: return
        val atMs = _uiState.value.let { st ->
            tappedAtMs.coerceIn(st.trimStartMs, if (st.trimEndMs > 0) st.trimEndMs else Long.MAX_VALUE)
        }
        _uiState.update { it.copy(markerSamplePoint = TapPoint(videoX, videoY), errorMessage = null) }
        viewModelScope.launch(Dispatchers.Default) {
            val frame = runCatching { barPathFrameTracker.extractFrameAt(videoPath, atMs) }.getOrNull()
            val state = _uiState.value
            // Circle in VIDEO px (the decoded frame can be smaller than a 4K video) — the same space as
            // the tracker's samples, so the label and the metres maths use one metersPerPixel.
            val circle = frame?.let { plateCircleDetector.detect(it, videoX.toDouble(), videoY.toDouble(), state.videoWidthPx) }
            val sel = if (circle != null) {
                PlateSelectionUi(circle.centerX.toFloat(), circle.centerY.toFloat(), (2 * circle.radiusPx).toFloat())
            } else {
                PlateSelectionUi(videoX, videoY, (2 * PlateCircleDetector.DEFAULT_RADIUS_WIDTH_FRACTION * state.videoWidthPx).toFloat())
            }
            val candidates = frame?.let { f ->
                plateCircleDetector.detectAll(f, state.videoWidthPx).map {
                    PlateSelectionUi(it.centerX.toFloat(), it.centerY.toFloat(), (2 * it.radiusPx).toFloat())
                }
            }.orEmpty()
            val mark = PlateMark(TapPoint(videoX, videoY), atMs, sel)
            trackingRunner.clear()
            _uiState.update {
                it.copy(
                    step = if (frame != null) CaptureStep.SCALE else CaptureStep.PLAYER,
                    calibrationFrame = frame, scaleCircle = sel, plateCandidates = candidates, currentMarks = listOf(mark), markMs = atMs,
                    errorMessage = if (frame != null) null else "Couldn't read that frame — try another one."
                )
            }
        }
    }

    /** CONFIRM → back to the player to tap again. */
    fun onBackToPlayer() {
        trackingRunner.clear()
        pendingAnalysis = null
        _uiState.update {
            it.copy(
                step = CaptureStep.PLAYER, calibrationFrame = null, scaleCircle = null, plateCandidates = emptyList(),
                currentMarks = emptyList(), errorMessage = null
            )
        }
    }

    /** PROCESSING — the plate was lost; the user tapped it again on the lost frame (video px). */
    fun onRetapLost(videoX: Float, videoY: Float) {
        trackingRunner.retap(videoX.toDouble(), videoY.toDouble())
    }

    /** PROCESSING — Cancel: stop tracking, back to the confirm screen. */
    fun onCancelAnalysis() {
        pendingAnalysis = null
        trackingRunner.clear()
        _uiState.update {
            it.copy(step = CaptureStep.SCALE, framesProcessed = 0, framesTotal = 0, errorMessage = null, analysisPhase = null)
        }
    }

    /** RESULTS (debug builds) — shares every tracked frame as a CSV file. */
    /**
     * "Report a tracking problem": zip of frames.csv, analysis.json (settings, tap point, scale,
     * confidence, metrics), device.txt and — only when [includeClip] — the trimmed clip; then the
     * share sheet. Nothing leaves the phone unless the user sends it.
     */
    fun onReportProblem(includeClip: Boolean) {
        val st = _uiState.value
        val mPerPx = resultsMetersPerPixel
        if (st.trackedSamples.isEmpty() || mPerPx <= 0.0 || st.isBuildingReport) return
        _uiState.update { it.copy(isBuildingReport = true) }
        viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                val csv = analyzeVideoSetUseCase.frameCsv(st.trackedSamples, mPerPx)
                val clip = st.videoPath?.takeIf { includeClip }?.let { path ->
                    val endMs = if (st.trimEndMs > 0) st.trimEndMs else st.videoDurationMs
                    com.saiyanstrong.util.barpath.TrackingReportBuilder.Clip(
                        sourcePath = path, startUs = st.trimStartMs * 1000, endUs = endMs * 1000,
                        alreadyTrimmed = st.isReopened
                    )
                }
                val zip = trackingReportBuilder.build(csv, reportJson(st, mPerPx), clip)
                sessionShareImageSaver.shareFile(zip, "application/zip", "SaiyanStrong tracking report")
            }.onFailure { if (it is CancellationException) throw it }
            _uiState.update { it.copy(isBuildingReport = false) }
        }
    }

    private fun reportJson(st: BarPathCaptureUiState, mPerPx: Double): String {
        val obj = kotlinx.serialization.json.buildJsonObject {
            put("exerciseId", kotlinx.serialization.json.JsonPrimitive(exerciseId))
            put("trimStartMs", kotlinx.serialization.json.JsonPrimitive(st.trimStartMs))
            put("trimEndMs", kotlinx.serialization.json.JsonPrimitive(st.trimEndMs))
            put("videoWidthPx", kotlinx.serialization.json.JsonPrimitive(st.videoWidthPx))
            put("videoHeightPx", kotlinx.serialization.json.JsonPrimitive(st.videoHeightPx))
            st.currentMarks.firstOrNull()?.let { m ->
                put("tap", kotlinx.serialization.json.buildJsonObject {
                    put("xPx", kotlinx.serialization.json.JsonPrimitive(m.tap.xPx))
                    put("yPx", kotlinx.serialization.json.JsonPrimitive(m.tap.yPx))
                    put("atMs", kotlinx.serialization.json.JsonPrimitive(m.atMs))
                })
            }
            st.scaleCircle?.let { c ->
                put("plateOutline", kotlinx.serialization.json.buildJsonObject {
                    put("centerXPx", kotlinx.serialization.json.JsonPrimitive(c.centerXVideo))
                    put("centerYPx", kotlinx.serialization.json.JsonPrimitive(c.centerYVideo))
                    put("widthPx", kotlinx.serialization.json.JsonPrimitive(c.diameterVideo))
                    put("heightPx", kotlinx.serialization.json.JsonPrimitive(c.heightVideo))
                })
            }
            put("metersPerPixel", kotlinx.serialization.json.JsonPrimitive(mPerPx))
            put("plateDiameterCm", kotlinx.serialization.json.JsonPrimitive(st.plateDiameterCm))
            put("weightKg", kotlinx.serialization.json.JsonPrimitive(resultsMassKg))
            put("lifterFacesRight", kotlinx.serialization.json.JsonPrimitive(st.lifterFacesRight))
            st.confidence?.let { c ->
                put("confidence", kotlinx.serialization.json.buildJsonObject {
                    put("level", kotlinx.serialization.json.JsonPrimitive(c.level.name))
                    put("camShiftPct", kotlinx.serialization.json.JsonPrimitive(c.camShiftPct))
                    put("rejectedFrac", kotlinx.serialization.json.JsonPrimitive(c.rejectedFrac))
                    put("medianInliers", kotlinx.serialization.json.JsonPrimitive(c.medianInliers))
                })
            }
            put("reps", kotlinx.serialization.json.buildJsonArray {
                st.repResults.forEach { r ->
                    val m = r.analysis.metrics
                    add(kotlinx.serialization.json.buildJsonObject {
                        put("index", kotlinx.serialization.json.JsonPrimitive(r.index))
                        put("meanVelocityMs", kotlinx.serialization.json.JsonPrimitive(r.analysis.meanConcentricVelocityMs))
                        put("peakVelocityMs", kotlinx.serialization.json.JsonPrimitive(r.analysis.peakVelocityMs))
                        put("romCm", kotlinx.serialization.json.JsonPrimitive(r.analysis.rangeOfMotionCm))
                        if (m != null) {
                            put("liftOffMs", kotlinx.serialization.json.JsonPrimitive(m.liftOffMs))
                            put("concentricEndMs", kotlinx.serialization.json.JsonPrimitive(m.concentricEndMs))
                            put("peakVelocityHeightCm", kotlinx.serialization.json.JsonPrimitive(m.peakVelocity.heightCm))
                            m.stickingPoint?.let { put("stickingHeightCm", kotlinx.serialization.json.JsonPrimitive(it.heightCm)) }
                            put("driftMinCm", kotlinx.serialization.json.JsonPrimitive(m.driftMinCm))
                            put("driftMaxCm", kotlinx.serialization.json.JsonPrimitive(m.driftMaxCm))
                            m.eccentricDurationMs?.let { put("eccentricDurationMs", kotlinx.serialization.json.JsonPrimitive(it)) }
                        }
                    })
                }
            })
            st.velocityLoss?.let { put("velocityLoss", kotlinx.serialization.json.JsonPrimitive(it)) }
        }
        return kotlinx.serialization.json.Json { prettyPrint = true }.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), obj)
    }

    fun onExportCsv() {
        val samples = _uiState.value.trackedSamples
        val mPerPx = resultsMetersPerPixel
        if (samples.isEmpty() || mPerPx <= 0.0) return
        viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                val csv = analyzeVideoSetUseCase.frameCsv(samples, mPerPx)
                sessionShareImageSaver.shareText(csv, "saiyanstrong-track.csv", "text/csv")
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
        }
    }

    /** RESULTS — path colour: speed ramp ↔ single colour (remembered). */
    fun onTogglePathColor() {
        val bySpeed = !_uiState.value.pathColorBySpeed
        _uiState.update { it.copy(pathColorBySpeed = bySpeed) }
        viewModelScope.launch { userRepository.setPathColorBySpeed(bySpeed) }
    }

    /** RESULTS — flip which way the lifter faces (remembered). */
    fun onToggleLifterFacing() {
        val facesRight = !_uiState.value.lifterFacesRight
        // Drift reads the other way round now: old summaries go; the user can ask again for the new facing.
        coachSummaryRequested.clear()
        _uiState.update { it.copy(lifterFacesRight = facesRight, coachSummaries = emptyMap()) }
        viewModelScope.launch { userRepository.setLifterFacesRight(facesRight) }
    }

    /** SCALE step — the user moved / resized the outline or picked a detected plate (video px). */
    fun onScaleCircleChanged(selection: PlateSelectionUi) {
        _uiState.update {
            it.copy(
                scaleCircle = selection.copy(
                    diameterVideo = selection.diameterVideo.coerceAtLeast(2 * MIN_SCALE_RADIUS_PX),
                    heightVideo = selection.heightVideo.coerceAtLeast(2 * MIN_SCALE_RADIUS_PX),
                ),
                errorMessage = null,
            )
        }
    }

    /**
     * SCALE step — the user tapped somewhere with no detected plate: look for one around that point
     * on the same frame (no need to go back to the player). Video px.
     */
    fun onScaleRetap(videoX: Float, videoY: Float) {
        val frame = _uiState.value.calibrationFrame ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val state = _uiState.value
            val c = plateCircleDetector.detect(frame, videoX.toDouble(), videoY.toDouble(), state.videoWidthPx)
            onScaleCircleChanged(PlateSelectionUi(c.centerX.toFloat(), c.centerY.toFloat(), (2 * c.radiusPx).toFloat()))
        }
    }

    /** Averages a small pixel neighborhood around the tap to reduce single-pixel noise. */
    private fun sampleMarkerColor(frame: Bitmap?, point: TapPoint, radius: Int = 2): MarkerColorProfile? {
        if (frame == null) return null
        val cx = point.xPx.toInt().coerceIn(0, frame.width - 1)
        val cy = point.yPx.toInt().coerceIn(0, frame.height - 1)
        var sumR = 0L; var sumG = 0L; var sumB = 0L; var count = 0
        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                val x = cx + dx
                val y = cy + dy
                if (x in 0 until frame.width && y in 0 until frame.height) {
                    val pixel = frame.getPixel(x, y)
                    sumR += android.graphics.Color.red(pixel)
                    sumG += android.graphics.Color.green(pixel)
                    sumB += android.graphics.Color.blue(pixel)
                    count++
                }
            }
        }
        if (count == 0) return null
        return MarkerColorProfile.sample((sumR / count).toInt(), (sumG / count).toInt(), (sumB / count).toInt())
    }

    /** SCALE step — restore the circle found at rep 1's bottom tap. */
    fun onResetScaleCircle() {
        val detected = trackingRunner.state.value.mark?.selection ?: return
        _uiState.update { it.copy(scaleCircle = detected) }
    }

    fun onPlateDiameterChanged(cm: String) {
        _uiState.update { it.copy(plateDiameterCm = cm) }
    }

    /**
     * CONFIRM → analyze. Scale from the plate circle (metersPerPixel = plate diameter / HORIZONTAL
     * diameter in px); the (possibly dragged) circle also sizes the tracker's template. Tracks the WHOLE
     * video from the tap (app-scoped runner, progress + Cancel on PROCESSING), then finds the reps and
     * computes per-rep metrics ([AnalyzeVideoSetUseCase]). A track already done for this exact mark is
     * reused.
     */
    fun onConfirmScale() {
        val state = _uiState.value
        val circle = state.scaleCircle
        val plateCm = state.plateDiameterCm.replace(',', '.').toDoubleOrNull()
        val videoPath = state.videoPath
        val tapMark = state.currentMarks.firstOrNull()
        val massKg = if (isStandalone) state.weightKgInput.toDoubleOrNull() else knownWeightKg

        if (circle == null || circle.diameterVideo <= 0f) {
            _uiState.update { it.copy(errorMessage = "Drag the circle's edge onto the plate's rim to set the scale.") }
            return
        }
        if (plateCm == null || plateCm !in 10.0..60.0) {
            _uiState.update { it.copy(errorMessage = "Enter the plate diameter in cm (10–60; 45 for 20/25 kg plates).") }
            return
        }
        if (isStandalone && (massKg == null || massKg <= 0.0)) {
            _uiState.update { it.copy(errorMessage = "Enter the weight lifted in this video (kg).") }
            return
        }
        if (videoPath == null || tapMark == null) return

        val mPerPx = metersPerPixel(plateDiameterMeters = plateCm / 100.0, diameterPx = circle.diameterVideo.toDouble())
        viewModelScope.launch { userRepository.setPlateDiameterCm(plateCm) }

        val mark = tapMark.copy(selection = circle)
        val request = AnalysisRequest(mPerPx, massKg ?: 0.0)
        val runner = trackingRunner.state.value
        _uiState.update {
            it.copy(
                step = CaptureStep.PROCESSING, errorMessage = null, framesProcessed = 0, framesTotal = 0,
                analysisPhase = null, livePath = emptyList(), magnifier = null, lostFrame = null, currentPoint = null
            )
        }
        val trimStartUs = state.trimStartUs()
        val trimEndUs = state.trimEndUs()
        if (!runner.tracking && runner.mark == mark && runner.samples.size >= 2 &&
            runner.trimStartUs == trimStartUs && runner.trimEndUs == trimEndUs
        ) {
            runAnalysis(request, runner.samples)
        } else {
            pendingAnalysis = request
            trackingRunner.startClip(videoPath, state.videoWidthPx, state.videoHeightPx, mark, trimStartUs, trimEndUs)
        }
    }

    /** Track → metres → reps → per-rep metrics (+ power), then RESULTS. */
    private fun runAnalysis(request: AnalysisRequest, trackedSamples: List<BarPathSample>) {
        val mPerPx = request.metersPerPixel
        val pixelsPerMeter = 1.0 / mPerPx
        val massKg = request.massKg
        resultsMassKg = massKg
        resultsMetersPerPixel = mPerPx
        coachSummaryRequested.clear()
        _uiState.update { it.copy(analysisPhase = AnalysisPhase.FINDING_REPS) }
        viewModelScope.launch(Dispatchers.Default) {
            // Impossible jumps (> 3 m/s) become LOST before any smoothing — used for the maths AND the overlay.
            val samples = runCatching { analyzeVideoSetUseCase.cleanTrack(trackedSamples, mPerPx) }.getOrDefault(trackedSamples)
            // Metres + uniform grid + SG → reps found in the track → per-rep metrics (+ power).
            val reps = runCatching {
                analyzeVideoSetUseCase.execute(samples, metersPerPixel = mPerPx, massKg = massKg).also {
                    _uiState.update { st -> st.copy(analysisPhase = AnalysisPhase.CALCULATING) }
                }.map { rep ->
                    val m = rep.analysis.metrics!!
                    val frames = analyzeBarPathUseCase.trackFrames(samples, pixelsPerMeter, m.liftOffMs, m.concentricEndMs)
                    RepResult(rep.index, rep.analysis, frames)
                }
            }.getOrNull()

            if (reps.isNullOrEmpty()) {
                _uiState.update {
                    it.copy(
                        step = if (it.isReopened) CaptureStep.ERROR else CaptureStep.SCALE, analysisPhase = null,
                        errorMessage = "No reps found — the bar has to rise at least 10 cm. Tap the plate hub on a frame " +
                            "where the bar is still on the floor, and check the circle sits on the plate."
                    )
                }
                return@launch
            }

            // The best rep (highest mean velocity) drives the velocity replay + share card.
            val best = reps.maxBy { it.analysis.meanConcentricVelocityMs }
            _uiState.update {
                it.copy(
                    step = CaptureStep.RESULTS, repResults = reps, analysisPhase = null,
                    confidence = MeasurementConfidenceCalculator.compute(
                        samples, reps.mapNotNull { r -> r.analysis.metrics }, it.videoWidthPx, it.videoHeightPx
                    ),
                    hasWeight = massKg > 0.0,
                    scaleLabel = scaleLabel(mPerPx),
                    analysis = best.analysis, trackedFrames = best.trackedFrames, trackedSamples = samples,
                    coachSummaries = emptyMap(),
                    // Asks once whether the logged set should take the video's rep count.
                    repMismatch = if (!it.isReopened && (isWorkoutSet || isLoggedSet) && knownReps > 0 && reps.size != knownReps)
                        reps.size to knownReps else null
                )
            }
            if (!_uiState.value.isReopened) refreshPr()
            refreshResultLabel()
            applyVelocityLoss(reps.map { r -> r.analysis.meanConcentricVelocityMs })
            refreshChangeVsLastTime(reps.first().analysis.meanConcentricVelocityMs)
            if (openDuoOnResult) {
                openDuoOnResult = false
                onOpenDuoPicker()
            }
        }
    }

    /** The bottom-left label of the result video. */
    private fun refreshResultLabel() {
        viewModelScope.launch {
            val lift = runCatching { exerciseRepository.getExerciseById(exerciseId).firstOrNull()?.name }.getOrNull() ?: "Lift"
            val state = _uiState.value
            val reps = if (knownReps > 0) knownReps else state.repResults.size
            _uiState.update {
                it.copy(resultLabel = resultLabel(lift, setNumber, setCount, state.setType, resultsMassKg, reps))
            }
        }
    }

    /** RESULTS — back to the trim step; the plate tap and the analysis are done again for the new range. */
    fun onReTrim() {
        if (_uiState.value.isReopened || _uiState.value.videoDurationMs <= 0) return
        pendingAnalysis = null
        trackingRunner.clear()
        _uiState.update {
            it.copy(
                step = CaptureStep.TRIM, repResults = emptyList(), analysis = null, trackedFrames = emptyList(),
                trackedSamples = emptyList(), confidence = null, calibrationFrame = null, scaleCircle = null,
                plateCandidates = emptyList(), currentMarks = emptyList(), resultLabel = null, repMismatch = null,
                errorMessage = null
            )
        }
    }

    /**
     * RESULTS — DELETE (confirmed on screen). Unsaved: discard and go back to record/import. Saved
     * (reopened): delete the analysis with its clip, thumbnail and track, then close.
     */
    fun onDeleteAnalysis() {
        val id = savedAnalysisId
        if (id <= 0L) {
            onRetry()
            return
        }
        viewModelScope.launch {
            runCatching { resultStore.delete(id) }
            _uiState.update { it.copy(saveFinished = true) }
        }
    }

    /**
     * RESULTS — the rep whose details are on screen. Coach tier only: fetches (or reads from the Room
     * cache) a short coaching summary for it. Any failure just leaves the card hidden.
     */
    fun onCoachSummaryNeeded(repIndex: Int) {
        val state = _uiState.value
        // No coaching read-out on numbers we don't trust.
        if (state.confidence?.level == ConfidenceLevel.RED) return
        if (!coachSummaryRequested.add(repIndex)) return
        val metrics = state.repResults.firstOrNull { it.index == repIndex }?.analysis?.metrics
            ?: state.analysis?.metrics?.takeIf { state.repResults.isEmpty() }
            ?: return
        val facesRight = state.lifterFacesRight
        val pickedRpe = state.rpe
        _uiState.update { it.copy(coachSummaryLoading = true) }
        viewModelScope.launch {
            val summary = runCatching {
                val lift = exerciseRepository.getExerciseById(exerciseId).firstOrNull()?.name ?: return@launch
                val rpe = if (isStandalone) pickedRpe else knownRpe
                getCoachSummaryUseCase.execute(
                    CoachSummaryRequest(lift, resultsMassKg, rpe, facesRight, metrics)
                )
            }.getOrNull()
            if (summary == null) {
                coachSummaryRequested.remove(repIndex) // the button can be tapped again
                _uiState.update { it.copy(coachSummaryLoading = false) }
                return@launch
            }
            _uiState.update {
                // Drop a late answer for a facing the user has since flipped away from.
                if (it.lifterFacesRight != facesRight) it.copy(coachSummaryLoading = false)
                else it.copy(coachSummaries = it.coachSummaries + (repIndex to summary), coachSummaryLoading = false)
            }
        }
    }

    fun onShowReplay() { _uiState.update { it.copy(showReplay = true) } }
    fun onHideReplay() { _uiState.update { it.copy(showReplay = false) } }

    /** Generate the shareable rep card (Canvas drawing on Dispatchers.Default) and open the share
     * sheet via the existing image-share util (cache PNG + FileProvider + ACTION_SEND). */
    fun onShareRep() {
        val state = _uiState.value
        val analysis = state.analysis ?: return
        val frames = state.trackedFrames
        if (frames.isEmpty()) return
        val weightKg = if (isStandalone) state.weightKgInput.toDoubleOrNull() ?: 0.0 else knownWeightKg
        viewModelScope.launch(Dispatchers.Default) {
            val exerciseName = runCatching {
                exerciseRepository.getExerciseById(exerciseId).firstOrNull()?.name
            }.getOrNull() ?: ""
            val metrics = analysis.metrics
            val tutSeconds = metrics?.let { (it.concentricEndMs - it.liftOffMs) / 1000.0 }
                ?: ((frames.last().timestampMs - frames.first().timestampMs) / 1000.0)
            val bitmap = RepCardGenerator.generateRepCard(
                RepCardData(
                    frames = frames,
                    exerciseName = exerciseName,
                    weightKg = weightKg,
                    meanVelocityMps = analysis.meanConcentricVelocityMs,
                    peakVelocityMps = analysis.peakVelocityMs,
                    romMeters = analysis.rangeOfMotionCm / 100.0,
                    tutSeconds = tutSeconds,
                    dateMs = System.currentTimeMillis(),
                    metrics = metrics,
                    confidenceLevel = state.confidence?.level ?: ConfidenceLevel.GREEN,
                    colorBySpeed = state.pathColorBySpeed
                )
            )
            sessionShareImageSaver.share(bitmap, "saiyanstrong-rep.png")
        }
    }

    /**
     * Saves the analysis with its set: a saved set (History) directly; a workout set once the workout
     * is saved (the id goes back to the workout screen); a gallery video gets a new "Video analysis"
     * set. One rep is stored per set — the best (highest mean velocity); the reopened result
     * recomputes every rep from the saved track.
     */
    fun onSave() {
        val state = _uiState.value
        if (state.isSaved || state.isReopened) return
        val reps = state.repResults
        val best = reps.maxByOrNull { it.analysis.meanConcentricVelocityMs }?.analysis ?: state.analysis ?: return
        val repCount = reps.size.coerceAtLeast(1)
        _uiState.update { it.copy(isSaved = true) }
        viewModelScope.launch {
          try {
            val targetSetId: Long? = when {
                isLoggedSet -> setLogId
                isStandalone -> createVideoAnalysisSetUseCase.execute(
                    exerciseId = exerciseId, weightKg = resultsMassKg, reps = repCount,
                    setType = state.setType, styleId = styleIdFor(repCount), dateMs = System.currentTimeMillis()
                )
                else -> null
            }
            val trimEndUs = if (state.trimEndMs > 0) state.trimEndMs * 1000 else state.videoDurationMs * 1000
            val analysisId = resultStore.save(
                BarPathResultStore.SaveRequest(
                    setLogId = targetSetId, exerciseId = exerciseId, sourceVideoPath = state.videoPath,
                    trimStartUs = state.trimStartUs(), trimEndUs = trimEndUs,
                    thumbnailAtUs = (best.metrics?.liftOffMs ?: state.trimStartMs) * 1000,
                    samples = state.trackedSamples, reps = listOf(best), confidence = state.confidence,
                    metersPerPixel = resultsMetersPerPixel, massKg = resultsMassKg,
                    isPr = state.isPr, isGallery = isStandalone,
                    velocityLoss = state.velocityLoss,
                    rep1MeanVelocityMs = state.repResults.firstOrNull()?.analysis?.meanConcentricVelocityMs
                )
            )
            savedAnalysisId = analysisId
            if (isLoggedSet) sessionRepository.updateSetType(setLogId, state.setType)
            trackingRunner.clear() // set saved — release it so a new session starts clean
            _uiState.update {
                it.copy(
                    saveFinished = true,
                    workoutLink = if (isWorkoutSet) WorkoutAnalysisLink(exerciseId, workoutSetIndex, analysisId, it.setType)
                    else null
                )
            }
          } catch (e: CancellationException) {
            throw e
          } catch (t: Throwable) {
            _uiState.update { it.copy(isSaved = false) } // nothing saved — SAVE can be tapped again
          }
        }
    }

    /** CONFIRM — the style of a gallery video. */
    fun onStyleSelected(choice: Long) {
        _uiState.update { it.copy(styleChoice = choice) }
    }

    /** The style of the set on screen; a gallery video follows the choice on the confirm screen. */
    private fun styleIdFor(reps: Int): Long? {
        if (!isStandalone) return knownStyleId
        val state = _uiState.value
        return when (state.styleChoice) {
            LiftStyle.AUTO_ID -> LiftStyle.forReps(state.liftStyles, reps)?.id
            LiftStyle.NONE_ID -> null
            else -> state.styleChoice
        }
    }

    /** CONFIRM — the set type for this set. */
    fun onSetTypeSelected(type: SetType) {
        _uiState.update { it.copy(setType = type) }
    }

    /** RESULTS — "Update the set?" → yes: the set takes the video's rep count. */
    fun onAcceptRepUpdate() {
        val (videoReps, _) = _uiState.value.repMismatch ?: return
        knownReps = videoReps
        _uiState.update {
            it.copy(
                repMismatch = null,
                workoutRepsUpdate = if (isWorkoutSet) WorkoutRepsUpdate(exerciseId, workoutSetIndex, videoReps) else null
            )
        }
        if (isLoggedSet) viewModelScope.launch { sessionRepository.updateSetReps(setLogId, videoReps) }
        refreshPr()
        refreshResultLabel()
    }

    fun onDismissRepMismatch() {
        _uiState.update { it.copy(repMismatch = null) }
    }

    /** The workout screen took the reps update. */
    fun onWorkoutRepsUpdateConsumed() {
        _uiState.update { it.copy(workoutRepsUpdate = null) }
    }

    /** PR check for the set this analysis belongs to (gallery: the set it will create). */
    private fun refreshPr() {
        val state = _uiState.value
        val weightKg = resultsMassKg
        val reps = if (isStandalone) state.repResults.size.coerceAtLeast(1) else knownReps
        if (weightKg <= 0.0 || reps <= 0) return
        viewModelScope.launch {
            val pr = runCatching {
                checkSetPrUseCase.execute(exerciseId, weightKg, reps, excludeSetLogId = setLogId.takeIf { it > 0 })
            }.getOrDefault(false)
            _uiState.update { it.copy(isPr = pr) }
        }
    }

    /** Opens a saved result: the kept clip, the saved track, every rep recomputed from it. */
    private fun openSavedAnalysis() {
        viewModelScope.launch {
            val loaded = resultStore.load(openAnalysisId)
            val record = loaded?.record
            val mPerPx = record?.metersPerPixel
            if (record == null || record.videoPath == null || mPerPx == null || loaded.samples.size < 2) {
                _uiState.update {
                    it.copy(
                        step = CaptureStep.ERROR,
                        errorMessage = "This analysis was saved before videos were kept with it, so it can't be opened."
                    )
                }
                return@launch
            }
            exerciseId = record.exerciseId
            openedCreatedAtMs = record.createdAtMs
            record.setLogId?.let { id ->
                sessionRepository.getLoggedSet(id)?.let { logged ->
                    knownWeightKg = logged.set.weightKg
                    knownReps = logged.set.reps
                    knownStyleId = logged.set.styleId
                    setNumber = logged.set.setNumber
                    setCount = logged.setCount
                    _uiState.update { it.copy(setType = logged.set.setType) }
                }
            }
            val (vw, vh) = runCatching { barPathFrameTracker.videoDimensions(record.videoPath) }.getOrDefault(0 to 0)
            _uiState.update {
                it.copy(
                    step = CaptureStep.PROCESSING, analysisPhase = AnalysisPhase.FINDING_REPS,
                    videoPath = record.videoPath, videoWidthPx = vw, videoHeightPx = vh,
                    trimStartMs = record.trimStartUs / 1000,
                    trimEndMs = if (record.trimEndUs == Long.MAX_VALUE) 0L else record.trimEndUs / 1000,
                    timeOffsetMs = record.videoStartUs / 1000,
                    isSaved = true, isReopened = true, isPr = record.isPr
                )
            }
            runAnalysis(AnalysisRequest(mPerPx, record.massKg ?: 0.0), loaded.samples)
        }
    }

    /** Speed loss for the set; the first time a fresh result passes the lift's target: vibrate, tone,
     * banner. A reopened result shows the number without alerting again. */
    private suspend fun applyVelocityLoss(means: List<Double>) {
        val loss = VelocityLoss.of(means)
        val target = runCatching { userRepository.getVelocityLossTargetPct(exerciseId).first() }
            .getOrDefault(DEFAULT_VELOCITY_LOSS_TARGET_PCT)
        val red = _uiState.value.confidence?.level == ConfidenceLevel.RED
        val alert = !red && !_uiState.value.isReopened && VelocityLoss.passedTarget(loss, target)
        _uiState.update { it.copy(velocityLoss = loss, velocityLossTargetPct = target, velocityLossAlert = alert) }
        if (alert) setAlertFeedback.alert()
    }

    private fun refreshChangeVsLastTime(rep1Ms: Double) {
        val mass = resultsMassKg
        if (mass <= 0.0 || exerciseId <= 0) return
        viewModelScope.launch {
            val reopened = _uiState.value.isReopened
            val repCount = _uiState.value.repResults.size.coerceAtLeast(1)
            val previous = runCatching {
                // Only sets done the same way; lifts without styles compare all sets.
                val styles = liftStyleRepository.getAll().first()[exerciseId].orEmpty()
                val styleIds = if (styles.isEmpty()) null else LiftStyle.sameSetupIds(styles, styleIdFor(repCount))
                barPathRepository.getPreviousSameWeight(
                    exerciseId, mass, excludeId = savedAnalysisId,
                    beforeMs = if (reopened) openedCreatedAtMs else System.currentTimeMillis(),
                    styleIds = styleIds
                )
            }.getOrNull() ?: return@launch
            val date = SimpleDateFormat("d MMM", Locale.US).format(Date(previous.createdAtMs))
            val delta = rep1Ms - previous.rep1MeanVelocityMs
            val text = (if (abs(delta) < 0.005) "±0.00" else (if (delta > 0) "+" else "−") + "%.2f".format(Locale.US, abs(delta))) + " m/s vs $date"
            _uiState.update { it.copy(changeVsLastTime = text) }
        }
    }

    fun onDismissVelocityLossAlert() {
        _uiState.update { it.copy(velocityLossAlert = false) }
    }

    /** DETAILS: target speed loss for this lift, 5–50% in 5% steps. */
    fun onChangeVelocityLossTarget(deltaPct: Int) {
        val target = (_uiState.value.velocityLossTargetPct + deltaPct).coerceIn(5, 50)
        _uiState.update { it.copy(velocityLossTargetPct = target) }
        if (exerciseId > 0) viewModelScope.launch { userRepository.setVelocityLossTargetPct(exerciseId, target) }
    }

    /** Duo: opens "compare with…" — other saved analyses of this lift, newest first (not this one). */
    fun onOpenDuoPicker() {
        val currentId = savedAnalysisId
        _uiState.update { it.copy(showDuoPicker = true, duoCanCompareOthers = currentId > 0L) }
        if (currentId <= 0L || exerciseId <= 0) return
        viewModelScope.launch {
            val list = runCatching { barPathRepository.getDuoCandidates(exerciseId).first() }.getOrDefault(emptyList())
            _uiState.update { it.copy(duoCandidates = list.filter { c -> c.id != currentId }) }
        }
    }

    fun onDismissDuoPicker() {
        _uiState.update { it.copy(showDuoPicker = false) }
    }

    /** Hands this result's clip to the Duo screen (as clip A). False when there's nothing to compare. */
    fun prepareDuo(): Boolean {
        val st = _uiState.value
        val path = st.videoPath ?: return false
        val reps = st.repResults.mapNotNull { it.analysis.metrics }
        if (reps.isEmpty() || resultsMetersPerPixel <= 0.0) return false
        duoSource.current = DuoClip(
            label = st.resultLabel ?: "This set", videoPath = path, timeOffsetMs = st.timeOffsetMs,
            widthPx = st.videoWidthPx, heightPx = st.videoHeightPx, samples = st.trackedSamples, reps = reps,
            metersPerPixel = resultsMetersPerPixel, level = st.confidence?.level ?: ConfidenceLevel.GREEN
        )
        _uiState.update { it.copy(showDuoPicker = false) }
        return true
    }

    fun onRetry() {
        calibratedProfile = null
        thumbnailJob?.cancel()
        autoTrimJob?.cancel()
        trackingRunner.clear()
        _uiState.value = BarPathCaptureUiState(
            plateDiameterCm = _uiState.value.plateDiameterCm, lifterFacesRight = _uiState.value.lifterFacesRight,
            pathColorBySpeed = _uiState.value.pathColorBySpeed,
            setType = _uiState.value.setType
        )
    }

    // Declared LAST so every StateFlow it touches (_uiState, pendingAnalysis) is initialised before the
    // collector's first (synchronous) emission — otherwise applyTrackState NPEs on a null field.
    init {
        // Mirror/restore the app-scoped tracking pass, so leaving the screen and coming back (or
        // backgrounding) doesn't interrupt a set — a fresh ViewModel restores from the runner.
        viewModelScope.launch { trackingRunner.state.collect { applyTrackState(it) } }
        viewModelScope.launch {
            val cm = userRepository.getPlateDiameterCm().first()
            val facesRight = userRepository.getLifterFacesRight().first()
            val bySpeed = userRepository.getPathColorBySpeed().first()
            _uiState.update { it.copy(plateDiameterCm = formatCm(cm), lifterFacesRight = facesRight, pathColorBySpeed = bySpeed) }
        }
        _uiState.update { it.copy(setType = initialSetType, styleChoice = routeStyleId) }
        if (isStandalone) {
            viewModelScope.launch {
                val styles = liftStyleRepository.getAll().first()[exerciseId].orEmpty().filter { !it.archived || it.id == routeStyleId }
                _uiState.update { it.copy(liftStyles = styles) }
            }
        }
        if (isLoggedSet) {
            // Weight, reps, RPE and set type come from the logged set.
            viewModelScope.launch {
                sessionRepository.getLoggedSet(setLogId)?.let { logged ->
                    val set = logged.set
                    setNumber = set.setNumber
                    setCount = logged.setCount
                    knownWeightKg = set.weightKg
                    knownReps = set.reps
                    knownRpe = set.rpe
                    knownStyleId = set.styleId
                    _uiState.update { it.copy(setType = set.setType) }
                }
            }
        }
        if (isReopen) openSavedAnalysis()
        viewModelScope.launch {
            val coach = runCatching { isCoachUseCase.execute() }.getOrDefault(false)
            _uiState.update { it.copy(isCoach = coach) }
        }
        viewModelScope.launch { resultStore.cleanUp() }
    }

    private companion object {
        /** Smallest radius a dragged scale circle may shrink to (video px). */
        const val MIN_SCALE_RADIUS_PX = 5f

        /** Shortest trim range (ms). */
        const val MIN_TRIM_MS = 500L

        fun formatCm(cm: Double): String = if (cm == Math.rint(cm)) cm.toLong().toString() else cm.toString()
    }
}
