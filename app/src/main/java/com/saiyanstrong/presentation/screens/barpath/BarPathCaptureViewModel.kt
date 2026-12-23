package com.saiyanstrong.presentation.screens.barpath

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.usecase.AnalyzeBarPathUseCase
import com.saiyanstrong.domain.usecase.AnalyzeVideoSetUseCase
import com.saiyanstrong.domain.usecase.CheckSetPrUseCase
import com.saiyanstrong.domain.usecase.CreateVideoAnalysisSetUseCase
import com.saiyanstrong.domain.usecase.GetCoachSummaryUseCase
import com.saiyanstrong.domain.util.GravityTimeline
import com.saiyanstrong.domain.util.GyroTimeline
import com.saiyanstrong.domain.util.MeasurementConfidenceCalculator
import com.saiyanstrong.util.SessionShareImageSaver
import com.saiyanstrong.util.SetAlertFeedback
import com.saiyanstrong.util.barpath.BarPathVideoImporter
import com.saiyanstrong.util.barpath.MotionEnergyScanner
import com.saiyanstrong.util.barpath.PlateCircleDetector
import com.saiyanstrong.util.barpath.VideoFrames
import com.saiyanstrong.util.barpath.VideoTimelineThumbnails
import com.saiyanstrong.util.barpath.metersPerPixel
import com.saiyanstrong.util.barpath.scaleLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Orchestrates the whole record → calibrate → track → analyze → save flow. MVP scope: one rep
 * per recording (the whole clip is treated as a single concentric phase) — automatic multi-rep
 * segmentation is a documented future enhancement, not built here (see SPEC.md §8).
 */
@HiltViewModel
class BarPathCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    videoFrames: VideoFrames,
    private val barPathVideoImporter: BarPathVideoImporter,
    private val analyzeBarPathUseCase: AnalyzeBarPathUseCase,
    barPathRepository: BarPathRepository,
    private val userRepository: UserRepository,
    private val exerciseRepository: ExerciseRepository,
    sessionShareImageSaver: SessionShareImageSaver,
    private val trackingRunner: BarPathTrackingRunner,
    plateCircleDetector: PlateCircleDetector,
    private val analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
    private val sessionRepository: SessionRepository,
    getCoachSummaryUseCase: GetCoachSummaryUseCase,
    motionEnergyScanner: MotionEnergyScanner,
    timelineThumbnails: VideoTimelineThumbnails,
    private val resultStore: BarPathResultStore,
    createVideoAnalysisSetUseCase: CreateVideoAnalysisSetUseCase,
    checkSetPrUseCase: CheckSetPrUseCase,
    duoSource: DuoSource,
    setAlertFeedback: SetAlertFeedback,
    trackingReportBuilder: com.saiyanstrong.util.barpath.TrackingReportBuilder,
    private val isCoachUseCase: com.saiyanstrong.domain.usecase.IsCoachUseCase,
    private val liftStyleRepository: com.saiyanstrong.domain.repository.LiftStyleRepository,
) : ViewModel() {

    private val session = BarPathSession(savedStateHandle)
    private val _uiState = session.uiState
    private val videoLoader = BarPathVideoLoader(session, viewModelScope, videoFrames, timelineThumbnails, motionEnergyScanner, trackingRunner)
    private val platePicker = BarPathPlatePicker(session, viewModelScope, videoFrames, plateCircleDetector, trackingRunner)
    private val saver = BarPathResultSaver(
        session, viewModelScope, resultStore, trackingRunner, videoFrames, barPathRepository, sessionRepository, userRepository,
        liftStyleRepository, createVideoAnalysisSetUseCase, checkSetPrUseCase, setAlertFeedback
    )
    private val sharing = BarPathResultSharing(
        session, viewModelScope, analyzeVideoSetUseCase, trackingReportBuilder, sessionShareImageSaver, exerciseRepository,
        barPathRepository, getCoachSummaryUseCase, duoSource
    )

    /** No set yet — a gallery video from the Home card. Saving creates its set. */
    val isStandalone: Boolean = session.isStandalone

    /** Opened by a long-press on a set's thumbnail: show the Duo picker once the result is ready. */
    private var openDuoOnResult: Boolean = savedStateHandle.get<Boolean>("duo") ?: false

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
            platePicker.showConfirm(st.mark)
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
            st.samples.size >= 2 -> platePicker.showConfirm(st.mark)
        }
    }

    private var pendingAnalysis: AnalysisRequest? = null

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

    val uiState: StateFlow<BarPathCaptureUiState> = _uiState.asStateFlow()

    val tipsDismissed: StateFlow<Boolean> = userRepository.getBarPathTipsDismissed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun onDismissTips() {
        viewModelScope.launch { userRepository.setBarPathTipsDismissed(true) }
    }

    fun onRecordingFinished(path: String?, gyroTimeline: GyroTimeline?, gravityTimeline: GravityTimeline?, focalMm: Double, sensorWidthMm: Double, videoStartUptimeNs: Long, errorDetail: String? = null) {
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
            isImportedVideo = false, gyroTimeline = gyroTimeline, gravityTimeline = gravityTimeline,
            focalMm = focalMm, 
            sensorWidthMm = sensorWidthMm, 
            videoStartUptimeNs = videoStartUptimeNs
        ) }
        videoLoader.loadVideo(path, failureMessage = "Couldn't read the recorded video.")
    }

    fun onGalleryVideoPicked(uri: Uri) {
        _uiState.update { it.copy(isPreparingVideo = true, isImportedVideo = true) }
        viewModelScope.launch(Dispatchers.Default) {
            val path = barPathVideoImporter.importFromGallery(uri)
            if (path == null) {
                _uiState.update {
                    it.copy(step = CaptureStep.ERROR, isPreparingVideo = false, errorMessage = "Couldn't import that video — try again.")
                }
            } else {
                videoLoader.loadVideo(path, failureMessage = "Couldn't read the imported video.")
            }
        }
    }

    fun onWeightKgChanged(kg: String) {
        _uiState.update { it.copy(weightKgInput = kg) }
    }

    /** Confirm screen — RPE for this video (null = none). */
    fun onRpeChanged(rpe: Float?) {
        _uiState.update { it.copy(rpe = rpe) }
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
        session.coachSummaryRequested.clear()
        _uiState.update { it.copy(lifterFacesRight = facesRight, coachSummaries = emptyMap()) }
        viewModelScope.launch { userRepository.setLifterFacesRight(facesRight) }
    }

    fun onPlateDiameterChanged(cm: String) {
        _uiState.update { it.copy(plateDiameterCm = cm) }
    }

    /**
     * CONFIRM → analyze. Scale from the plate circle (metersPerPixel = plate diameter / its LONGEST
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
        val massKg = if (session.isStandalone) state.weightKgInput.toDoubleOrNull() else session.knownWeightKg

        if (circle == null || circle.diameterVideo <= 0f) {
            _uiState.update { it.copy(errorMessage = "Drag the circle's edge onto the plate's rim to set the scale.") }
            return
        }
        if (plateCm == null || plateCm !in 10.0..60.0) {
            _uiState.update { it.copy(errorMessage = "Enter the plate diameter in cm (10–60; 45 for 20/25 kg plates).") }
            return
        }
        if (session.isStandalone && (massKg == null || massKg <= 0.0)) {
            _uiState.update { it.copy(errorMessage = "Enter the weight lifted in this video (kg).") }
            return
        }
        if (videoPath == null || tapMark == null) return

        val mPerPx = metersPerPixel(plateDiameterMeters = plateCm / 100.0, diameterPx = circle.longestVideo.toDouble())
        viewModelScope.launch { userRepository.setPlateDiameterCm(plateCm) }

        val mark = tapMark.copy(selection = circle)
        val request = AnalysisRequest(mPerPx, massKg ?: 0.0, circle.tilt, tapMark.phoneLean)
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
        session.resultsMassKg = massKg
        session.resultsMetersPerPixel = mPerPx
        session.coachSummaryRequested.clear()
        _uiState.update { it.copy(analysisPhase = AnalysisPhase.FINDING_REPS) }
        viewModelScope.launch(Dispatchers.Default) {
            // Impossible jumps (> 3 m/s) become LOST before any smoothing — used for the maths AND the overlay.
            val track = trackedSamples.map { it.copy(plateTilt = request.tilt ?: it.plateTilt, phoneLean = request.phoneLean ?: it.phoneLean) }
            val samples = runCatching { analyzeVideoSetUseCase.cleanTrack(track, mPerPx) }.getOrDefault(track)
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
                    repMismatch = if (!it.isReopened && (session.isWorkoutSet || session.isLoggedSet) && session.knownReps > 0 && reps.size != session.knownReps)
                        reps.size to session.knownReps else null
                )
            }
            if (!_uiState.value.isReopened) saver.refreshPr()
            refreshResultLabel()
            saver.applyVelocityLoss(reps.map { r -> r.analysis.meanConcentricVelocityMs })
            saver.refreshChangeVsLastTime(reps.first().analysis.meanConcentricVelocityMs)
            if (openDuoOnResult) {
                openDuoOnResult = false
                onOpenDuoPicker()
            }
        }
    }

    /** The bottom-left label of the result video. */
    private fun refreshResultLabel() {
        viewModelScope.launch {
            val lift = runCatching { exerciseRepository.getExerciseById(session.exerciseId).firstOrNull()?.name }.getOrNull() ?: "Lift"
            val state = _uiState.value
            val reps = if (session.knownReps > 0) session.knownReps else state.repResults.size
            _uiState.update {
                it.copy(resultLabel = resultLabel(lift, session.setNumber, session.setCount, state.setType, session.resultsMassKg, reps))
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

    fun onShowReplay() { _uiState.update { it.copy(showReplay = true) } }
    fun onHideReplay() { _uiState.update { it.copy(showReplay = false) } }

    /** CONFIRM — the style of a gallery video. */
    fun onStyleSelected(choice: Long) {
        _uiState.update { it.copy(styleChoice = choice) }
    }

    /** CONFIRM — the set type for this set. */
    fun onSetTypeSelected(type: SetType) {
        _uiState.update { it.copy(setType = type) }
    }

    /** RESULTS — "Update the set?" → yes: the set takes the video's rep count. */
    fun onAcceptRepUpdate() {
        val (videoReps, _) = _uiState.value.repMismatch ?: return
        session.knownReps = videoReps
        _uiState.update {
            it.copy(
                repMismatch = null,
                workoutRepsUpdate = if (session.isWorkoutSet) WorkoutRepsUpdate(session.exerciseId, session.workoutSetIndex, videoReps) else null
            )
        }
        if (session.isLoggedSet) viewModelScope.launch { sessionRepository.updateSetReps(session.setLogId, videoReps) }
        saver.refreshPr()
        refreshResultLabel()
    }

    fun onDismissRepMismatch() {
        _uiState.update { it.copy(repMismatch = null) }
    }

    /** The workout screen took the reps update. */
    fun onWorkoutRepsUpdateConsumed() {
        _uiState.update { it.copy(workoutRepsUpdate = null) }
    }

    fun onRetry() {
        videoLoader.cancelJobs()
        trackingRunner.clear()
        _uiState.value = BarPathCaptureUiState(
            plateDiameterCm = _uiState.value.plateDiameterCm, lifterFacesRight = _uiState.value.lifterFacesRight,
            pathColorBySpeed = _uiState.value.pathColorBySpeed,
            setType = _uiState.value.setType
        )
    }

    // Loading and trimming, the plate circle, saving and sharing live in their own classes.
    fun onTrimRangeChanged(startMs: Long, endMs: Long) = videoLoader.onTrimRangeChanged(startMs, endMs)
    fun onAutoTrim() = videoLoader.onAutoTrim()
    fun onConfirmTrim() = videoLoader.onConfirmTrim()
    fun onBackToTrim() = videoLoader.onBackToTrim()
    fun onSave() = saver.onSave()
    fun onDeleteAnalysis() = saver.onDeleteAnalysis(::onRetry)
    fun onDismissVelocityLossAlert() = saver.onDismissVelocityLossAlert()
    fun onChangeVelocityLossTarget(deltaPct: Int) = saver.onChangeVelocityLossTarget(deltaPct)
    fun onReportProblem(includeClip: Boolean) = sharing.onReportProblem(includeClip)
    fun onExportCsv() = sharing.onExportCsv()
    fun onCoachSummaryNeeded(repIndex: Int) = sharing.onCoachSummaryNeeded(repIndex)
    fun onShareRep() = sharing.onShareRep()
    fun onOpenDuoPicker() = sharing.onOpenDuoPicker()
    fun onDismissDuoPicker() = sharing.onDismissDuoPicker()
    fun prepareDuo(): Boolean = sharing.prepareDuo()
    fun onSegmentTap(videoX: Float, videoY: Float, tappedAtMs: Long) = platePicker.onSegmentTap(videoX, videoY, tappedAtMs)
    fun onScaleCircleChanged(selection: PlateSelectionUi) = platePicker.onScaleCircleChanged(selection)
    fun onScaleRetap(videoX: Float, videoY: Float) = platePicker.onScaleRetap(videoX, videoY)
    fun onResetScaleCircle() = platePicker.onResetScaleCircle()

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
        _uiState.update { it.copy(setType = session.initialSetType, styleChoice = session.routeStyleId) }
        if (session.isStandalone) {
            viewModelScope.launch {
                val styles = liftStyleRepository.getAll().first()[session.exerciseId].orEmpty().filter { !it.archived || it.id == session.routeStyleId }
                _uiState.update { it.copy(liftStyles = styles) }
            }
        }
        if (session.isLoggedSet) {
            // Weight, reps, RPE and set type come from the logged set.
            viewModelScope.launch {
                sessionRepository.getLoggedSet(session.setLogId)?.let { logged ->
                    val set = logged.set
                    session.setNumber = set.setNumber
                    session.setCount = logged.setCount
                    session.knownWeightKg = set.weightKg
                    session.knownReps = set.reps
                    session.knownRpe = set.rpe
                    session.knownStyleId = set.styleId
                    _uiState.update { it.copy(setType = set.setType) }
                }
            }
        }
        if (session.isReopen) saver.openSavedAnalysis(::runAnalysis)
        viewModelScope.launch {
            val coach = runCatching { isCoachUseCase.execute() }.getOrDefault(false)
            _uiState.update { it.copy(isCoach = coach) }
        }
        viewModelScope.launch { resultStore.cleanUp() }
    }

    private companion object {
        fun formatCm(cm: Double): String = if (cm == Math.rint(cm)) cm.toLong().toString() else cm.toString()
    }
}
