package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseUsage
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.repository.BarPathRepository
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.usecase.AnalyzeBarPathUseCase
import com.zudon.app.domain.usecase.AnalyzeVideoSetUseCase
import com.zudon.app.domain.usecase.ChangeSetExerciseUseCase
import com.zudon.app.domain.usecase.CheckSetPrUseCase
import com.zudon.app.domain.usecase.CreateVideoAnalysisSetUseCase
import com.zudon.app.domain.usecase.GetCoachSummaryUseCase
import com.zudon.app.domain.usecase.GetRomBookUseCase
import com.zudon.app.domain.util.CameraInUse
import com.zudon.app.domain.util.GravityTimeline
import com.zudon.app.domain.util.GyroTimeline
import com.zudon.app.presentation.screens.workout.RowValues
import com.zudon.app.presentation.screens.workout.text
import com.zudon.app.util.SessionShareImageSaver
import com.zudon.app.util.SetAlertFeedback
import com.zudon.app.util.barpath.BarPathVideoImporter
import com.zudon.app.util.barpath.MotionEnergyScanner
import com.zudon.app.util.barpath.PlateFinder
import com.zudon.app.util.barpath.PlateFrameReader
import com.zudon.app.util.barpath.RecordingCache
import com.zudon.app.util.barpath.VideoFrames
import com.zudon.app.util.barpath.VideoTimelineThumbnails
import com.zudon.app.util.barpath.metersPerPixel
import com.zudon.app.util.barpath.shiftTrack
import com.zudon.app.util.rest.RestTimerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The whole record → trim → tap → track → check the plate → results → save flow. The parts live in their own classes.
 */
@HiltViewModel
class BarPathCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    videoFrames: VideoFrames,
    private val barPathVideoImporter: BarPathVideoImporter,
    analyzeBarPathUseCase: AnalyzeBarPathUseCase,
    barPathRepository: BarPathRepository,
    private val userRepository: UserRepository,
    private val exerciseRepository: ExerciseRepository,
    sessionShareImageSaver: SessionShareImageSaver,
    private val trackingRunner: BarPathTrackingRunner,
    plateFinder: PlateFinder,
    plateFrameReader: PlateFrameReader,
    analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
    getRomBookUseCase: GetRomBookUseCase,
    private val sessionRepository: SessionRepository,
    getCoachSummaryUseCase: GetCoachSummaryUseCase,
    motionEnergyScanner: MotionEnergyScanner,
    timelineThumbnails: VideoTimelineThumbnails,
    private val resultStore: BarPathResultStore,
    createVideoAnalysisSetUseCase: CreateVideoAnalysisSetUseCase,
    checkSetPrUseCase: CheckSetPrUseCase,
    duoSource: DuoSource,
    setAlertFeedback: SetAlertFeedback,
    trackingReportBuilder: com.zudon.app.util.barpath.TrackingReportBuilder,
    pathVideoExporter: com.zudon.app.util.barpath.PathVideoExporter,
    videoGallerySaver: com.zudon.app.util.VideoGallerySaver,
    private val isCoachUseCase: com.zudon.app.domain.usecase.IsCoachUseCase,
    private val liftStyleRepository: com.zudon.app.domain.repository.LiftStyleRepository,
    private val recordingCache: RecordingCache,
    changeSetExerciseUseCase: ChangeSetExerciseUseCase,
    videoMeasurer: VideoMeasurer,
    rest: RestTimerController,
    pendingClips: com.zudon.app.domain.repository.PendingClipRepository,
    getBodyFilmUseCase: com.zudon.app.domain.usecase.GetBodyFilmUseCase,
) : ViewModel() {

    /** The rest that runs in the workout. */
    val restSeconds: StateFlow<Int?> = rest.seconds

    private val session = BarPathSession(savedStateHandle)
    private val _uiState = session.uiState
    private val videoLoader = BarPathVideoLoader(session, viewModelScope, videoFrames, timelineThumbnails, motionEnergyScanner, trackingRunner)
    internal val clips = ClipOpener(session, viewModelScope, savedStateHandle, pendingClips, recordingCache, videoLoader)
    private val platePicker = BarPathPlatePicker(session, viewModelScope, plateFinder, plateFrameReader, trackingRunner)
    private val saver = BarPathResultSaver(
        session, viewModelScope, resultStore, trackingRunner, videoFrames, barPathRepository, sessionRepository, userRepository,
        liftStyleRepository, createVideoAnalysisSetUseCase, checkSetPrUseCase, setAlertFeedback, recordingCache, pendingClips
    )
    private val sharing = BarPathResultSharing(
        session, viewModelScope, analyzeVideoSetUseCase, trackingReportBuilder, sessionShareImageSaver, exerciseRepository,
        barPathRepository, getCoachSummaryUseCase, duoSource
    )

    /** "Post": the page that saves or shares the video with the overlay in it. */
    internal val posting = BarPathVideoPosting(
        session, viewModelScope, userRepository, pathVideoExporter, videoGallerySaver, sessionShareImageSaver
    )

    private val analyzer = BarPathAnalyzer(
        session, viewModelScope, analyzeVideoSetUseCase, analyzeBarPathUseCase, getRomBookUseCase, exerciseRepository, saver,
        onShown = {
            if (openDuoOnResult) {
                openDuoOnResult = false
                onOpenDuoPicker()
            }
        }
    )
    /** Pull-ups, chin-ups and dips: the taps on the body in place of a plate. */
    internal val body = BodyPointPicker(
        session, viewModelScope, plateFrameReader, getBodyFilmUseCase, trackingRunner, analyzer, liftStyleRepository
    )
    private val liftChanger = BarPathLiftChanger(
        session, viewModelScope, exerciseRepository, liftStyleRepository, trackingRunner, analyzer, saver, changeSetExerciseUseCase, videoMeasurer,
        platePicker, body
    )
    private val scaleFixer = BarPathScaleFixer(
        session, viewModelScope, platePicker, analyzer, resultStore, userRepository
    )

    /** No set yet — a gallery video from the Home card. Saving creates its set. */
    val isStandalone: Boolean = session.isStandalone
    /** A video that was kept for later. */
    val isClip: Boolean = session.isClip

    /** Opened by a long-press on a set's thumbnail: show the Duo picker once the result is ready. */
    private var openDuoOnResult: Boolean = savedStateHandle.get<Boolean>("duo") ?: false

    private fun applyTrackState(st: SetTrackState) {
        if (session.isReopen) return // a saved result is never tracked again
        _uiState.update { base ->
            base.restoredFrom(st).copy(
                framesProcessed = st.framesProcessed,
                framesTotal = st.framesTotal,
                msPerFrame = st.msPerFrame.ifEmpty { base.msPerFrame },
                livePath = st.livePath,
                magnifier = st.magnifier,
                currentlyLost = st.currentlyLost,
                currentPoint = st.currentPoint,
                lostFrame = st.lostFrame,
                bodyTaps = st.body ?: base.bodyTaps,
                followedOutline = st.plate?.start?.outline ?: base.followedOutline,
                calibrationFrame = st.picture ?: base.calibrationFrame,
                currentMarks = st.mark?.let { listOf(it) } ?: base.currentMarks
            )
        }
        if (st.tracking) return
        // PLAYER = a fresh ViewModel restored onto a finished track.
        val waiting = _uiState.value.let { it.step == CaptureStep.PLAYER || it.step == CaptureStep.PROCESSING && it.analysisPhase == null }
        when {
            !waiting -> Unit
            st.samples.size >= 2 -> if (st.body != null) body.onFollowed(st) else platePicker.check(st)
            st.failedMessage != null -> _uiState.update { it.copy(step = CaptureStep.PLAYER, errorMessage = st.failedMessage) }
        }
    }

    val uiState: StateFlow<BarPathCaptureUiState> = _uiState.asStateFlow()

    val tipsDismissed: StateFlow<Boolean> = userRepository.getBarPathTipsDismissed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val bodyTipsDismissed: StateFlow<Boolean> = userRepository.getBodyFilmTipsDismissed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** For the list behind the name of the lift. */
    val exercises: StateFlow<List<Exercise>> = exerciseRepository.getAllExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val exerciseUsage: StateFlow<Map<Int, ExerciseUsage>> = exerciseRepository.getExerciseUsage()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun onDismissTips() {
        val isBody = _uiState.value.filmKind?.isBody == true
        viewModelScope.launch { if (isBody) userRepository.setBodyFilmTipsDismissed(true) else userRepository.setBarPathTipsDismissed(true) }
    }

    /** [filmedMs] = when STOP was tapped. */
    fun onRecordingFinished(
        path: String?, gyroTimeline: GyroTimeline?, gravityTimeline: GravityTimeline?, camera: CameraInUse?, videoStartUptimeNs: Long,
        filmedMs: Long, lengthMs: Long, errorDetail: String? = null
    ) {
        if (path == null) {
            val detail = errorDetail?.let { "\n($it)" } ?: ""
            _uiState.update {
                it.copy(
                    step = CaptureStep.ERROR,
                    errorMessage = "Recording failed.$detail"
                )
            }
            return
        }
        // The workout ticked its row when the recording was there.
        session.isTicked = true
        _uiState.update { it.copy(
            workoutSet = it.workoutSet?.copy(isTicked = true), isImportedVideo = false, gyroTimeline = gyroTimeline, gravityTimeline = gravityTimeline,
            recordedWith = camera,
            videoStartUptimeNs = videoStartUptimeNs
        ) }
        if (session.isWorkoutSet) clips.onFilmed(path, filmedMs, lengthMs)
        else videoLoader.loadVideo(path, failureMessage = "Couldn't read the recorded video.")
    }

    private var importJob: Job? = null
    fun onGalleryVideoPicked(uri: Uri) {
        importJob?.cancel()
        _uiState.update { it.copy(isPreparingVideo = true, isImportedVideo = true, recordedWith = null) }
        importJob = viewModelScope.launch(Dispatchers.Default) {
            val path = barPathVideoImporter.importFromGallery(uri)
            if (path == null) {
                _uiState.update { it.copy(step = CaptureStep.ERROR, isPreparingVideo = false, errorMessage = UNREADABLE_VIDEO) }
            } else {
                videoLoader.loadVideo(path, failureMessage = UNREADABLE_VIDEO)
            }
        }
    }

    fun onWeightKgChanged(kg: String) = _uiState.update { it.copy(weightKgInput = kg) }

    /** Confirm screen — RPE for this video (null = none). */
    fun onRpeChanged(rpe: Float?) = _uiState.update { it.copy(rpe = rpe) }

    /** The check screen, or Stop while tracking → back to the player to tap again. */
    fun onBackToPlayer() {
        if (_uiState.value.analysisPhase != null) return // only the numbers are left, that takes a moment
        dropTrack()
        _uiState.update { it.copy(step = CaptureStep.PLAYER, framesProcessed = 0, framesTotal = 0) }
    }

    /** The track and everything tapped for it. */
    private fun dropTrack() {
        trackingRunner.clear()
        platePicker.reset()
        body.reset()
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

    fun onPlateDiameterChanged(cm: String) = _uiState.update { it.copy(plateDiameterCm = cm) }

    /**
     * The check screen → the numbers. Scale from the biggest plate (metersPerPixel = plate diameter / its LONGEST
     * diameter in px), movement from the track that's already there, moved to that plate's centre. Then finds the
     * reps and computes per-rep metrics ([AnalyzeVideoSetUseCase]).
     */
    fun onConfirmScale() {
        val state = _uiState.value
        val check = state.plateCheck
        val plateCm = state.plateCm()
        val massKg = if (session.isStandalone) state.weightKgInput.toDoubleOrNull() else session.knownWeightKg

        val scaleError = state.scaleError()
        if (scaleError != null || check == null || plateCm == null) {
            _uiState.update { it.copy(errorMessage = scaleError) }
            return
        }
        if (session.isStandalone && (massKg == null || massKg <= 0.0)) {
            _uiState.update { it.copy(errorMessage = "Enter the weight lifted in this video (kg).") }
            return
        }
        val outline = check.selection
        val mPerPx = metersPerPixel(plateDiameterMeters = plateCm / 100.0, diameterPx = outline.longestVideo.toDouble())
        viewModelScope.launch { userRepository.setPlateDiameterCm(plateCm) }

        val request = AnalysisRequest(
            mPerPx, massKg ?: 0.0, outline.tilt, state.currentMarks.firstOrNull()?.phoneLean, plateUnsure = check.warning != null
        )
        _uiState.update { it.copy(step = CaptureStep.PROCESSING, errorMessage = null, analysisPhase = AnalysisPhase.FINDING_REPS) }
        analyzer.runAnalysis(request, shiftTrack(platePicker.trackedSamples, check.line))
    }

    /** RESULTS — back to the trim step; the plate tap and the analysis are done again for the new range. */
    fun onReTrim() {
        if (_uiState.value.isReopened || _uiState.value.videoDurationMs <= 0) return
        dropTrack()
        _uiState.update { it.withoutResult().copy(step = CaptureStep.TRIM) }
    }

    /** Back for a video without a set: result → plate check → plate tap → trim. */
    fun onStepBack() {
        when (_uiState.value.step) {
            CaptureStep.RESULTS -> _uiState.update { it.withoutResult().copy(step = if (it.bodyTaps != null) CaptureStep.BODY_CHECK else CaptureStep.SCALE) }
            CaptureStep.FIX_SCALE -> onFixScaleCancel()
            CaptureStep.SCALE, CaptureStep.BODY_CHECK, CaptureStep.PROCESSING, CaptureStep.TAPS -> onBackToPlayer()
            CaptureStep.PLAYER -> onBackToTrim()
            CaptureStep.RECORDING, CaptureStep.FILMED, CaptureStep.TRIM, CaptureStep.ERROR -> Unit
        }
    }

    fun onShowReplay() { _uiState.update { it.copy(showReplay = true) } }
    fun onHideReplay() { _uiState.update { it.copy(showReplay = false) } }

    /** CONFIRM — the style of a gallery video. */
    fun onStyleSelected(choice: Long) = _uiState.update { it.copy(styleChoice = choice) }

    /** CONFIRM — the set type for this set. */
    fun onSetTypeSelected(type: SetType) = _uiState.update { it.copy(setType = type) }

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
        analyzer.refreshResultLabel()
    }

    fun onDismissRepMismatch() {
        _uiState.update { it.copy(repMismatch = null) }
    }

    /** The workout screen took the reps update. */
    fun onWorkoutRepsUpdateConsumed() {
        _uiState.update { it.copy(workoutRepsUpdate = null) }
    }

    /** The video and everything worked out from it are gone. */
    fun onThrowAway() {
        videoLoader.cancelJobs()
        analyzer.cancel()
        dropTrack()
        recordingCache.delete(_uiState.value.videoPath)
    }

    /** Back from a video that was kept for later. */
    fun onLeaveClip() {
        onThrowAway() // everything but the video: that isn't in the cache
        clips.onLeave()
    }

    /** The user left during the recording; it comes when this view model may already be gone. */
    fun onRecordingThrownAway(path: String?) = recordingCache.delete(path)

    /** Another video of the same lift. The original in the gallery stays, only the copy goes. */
    fun onNewVideo() {
        if (session.isStandalone && !_uiState.value.isSaved) onRetry()
    }

    fun onRetry() {
        onThrowAway()
        _uiState.value = BarPathCaptureUiState(
            plateDiameterCm = _uiState.value.plateDiameterCm, lifterFacesRight = _uiState.value.lifterFacesRight,
            pathColorBySpeed = _uiState.value.pathColorBySpeed,
            isInRunningWorkout = _uiState.value.isInRunningWorkout, isCoach = _uiState.value.isCoach, setType = _uiState.value.setType, workoutSet = _uiState.value.workoutSet,
            liftName = _uiState.value.liftName, liftStyles = _uiState.value.liftStyles, styleChoice = _uiState.value.styleChoice, filmKind = _uiState.value.filmKind
        )
        viewModelScope.launch { body.load() }
        if (isClip) openClip()
    }

    private fun openClip() {
        clips.showPreparing()
        viewModelScope.launch { clips.open() }
    }

    // Loading and trimming, the plate, saving and sharing live in their own classes.
    fun onTrimRangeChanged(startMs: Long, endMs: Long) = videoLoader.onTrimRangeChanged(startMs, endMs)
    fun onAutoTrim() = videoLoader.onAutoTrim()
    fun onConfirmTrim() {
        clips.onTrimmed()
        videoLoader.onConfirmTrim()
    }
    fun onBackToTrim() {
        platePicker.cancel()
        body.reset()
        videoLoader.onBackToTrim()
    }
    fun onSave() = saver.onSave()
    fun onDeleteAnalysis() = saver.onDeleteAnalysis(
        onDiscard = {
            if (isClip) onLeaveClip()
            else if (session.isWorkoutSet) { // back to the workout: its set is done
                onThrowAway()
                _uiState.update { it.copy(saveFinished = true) }
            } else onRetry()
        }
    )
    fun onDismissVelocityLossAlert() = saver.onDismissVelocityLossAlert()
    fun onChangeVelocityLossTarget(deltaPct: Int) = saver.onChangeVelocityLossTarget(deltaPct)
    fun onReportProblem(includeClip: Boolean) = sharing.onReportProblem(includeClip)
    fun onExportCsv() = sharing.onExportCsv()
    fun onCoachSummaryNeeded(repIndex: Int) = sharing.onCoachSummaryNeeded(repIndex)
    fun onShareRep(selectedIndex: Int?) = sharing.onShareRep(selectedIndex)
    fun onRepCardMade(picture: Bitmap?) = sharing.onRepCardMade(picture)
    fun onOpenDuoPicker() = sharing.onOpenDuoPicker()
    fun onDismissDuoPicker() = sharing.onDismissDuoPicker()
    fun prepareDuo(): Boolean = sharing.prepareDuo()
    fun onSegmentTap(videoX: Float, videoY: Float, tappedAtMs: Long) = platePicker.onSegmentTap(videoX, videoY, tappedAtMs)
    fun onRetapLost(videoX: Float, videoY: Float) = platePicker.onRetapLost(videoX, videoY)
    fun onPictureTap(atMs: Long, videoX: Float, videoY: Float) = platePicker.onPictureTap(atMs, videoX, videoY)
    fun onRemoveTap(atMs: Long) = platePicker.onRemoveTap(atMs)
    fun onOutlineByHand(atMs: Long, line: PlateSelectionUi) = platePicker.onOutlineByHand(atMs, line)
    fun onLineIsRight() = platePicker.onLineIsRight()
    fun onLiftPicked(exercise: Exercise) = liftChanger.onPicked(exercise)
    fun onLiftAnswer(allSets: Boolean) = liftChanger.onAnswer(allSets)
    fun onDismissLiftQuestion() = liftChanger.onDismissQuestion()
    fun onDismissLiftNotice() = liftChanger.onDismissNotice()
    fun onFixPlateSize() = scaleFixer.onOpen()
    fun onFixScaleDone() = scaleFixer.onDone()
    fun onFixScaleCancel() = scaleFixer.onCancel()

    // Declared LAST so every StateFlow it touches (_uiState) is initialised before the
    // collector's first (synchronous) emission — otherwise applyTrackState NPEs on a null field.
    init {
        if (isClip) {
            trackingRunner.clear()
            clips.showPreparing()
        }
        // The track in progress was given another lift on the check screen: keep that when the screen is opened the same way
        // again. Opened with a different lift, that one counts.
        if (session.isStandalone) {
            trackingRunner.state.value.changedLift?.takeIf { it.openedWithId == session.exerciseId }?.let { session.changeLift(it.exerciseId) }
        }
        // A track that somebody left halfway belongs to another set. It's kept only when Android closed this screen and brings it back.
        if (session.isWorkoutSet && savedStateHandle.get<Boolean>(WAS_OPEN) != true) trackingRunner.clear()
        savedStateHandle[WAS_OPEN] = true
        // Mirror/restore the app-scoped tracking pass, so leaving the screen and coming back (or
        // backgrounding) doesn't interrupt a set — a fresh ViewModel restores from the runner.
        viewModelScope.launch { trackingRunner.state.collect { applyTrackState(it) } }
        viewModelScope.launch {
            val cm = userRepository.getPlateDiameterCm().first()
            val facesRight = userRepository.getLifterFacesRight().first()
            val bySpeed = userRepository.getPathColorBySpeed().first()
            _uiState.update { it.copy(plateDiameterCm = formatCm(cm), lifterFacesRight = facesRight, pathColorBySpeed = bySpeed) }
            // After the settings: the video brings its own.
            clips.restore()
            clips.open()
        }
        _uiState.update { it.copy(setType = session.initialSetType, styleChoice = session.routeStyleId) }
        if (session.isStandalone) liftChanger.load()
        viewModelScope.launch { body.load() }
        if (session.isWorkoutSet) {
            val load = RowValues(session.knownWeightKg, session.knownReps, rpe = null, isFailure = false).text.orEmpty()
            _uiState.update {
                it.copy(workoutSet = WorkoutSetUi(session.setPlace.number, exerciseName = null, load, session.isTicked), isInRunningWorkout = true)
            }
            viewModelScope.launch {
                val name = exerciseRepository.getExerciseById(session.exerciseId).first()?.name
                _uiState.update { it.copy(workoutSet = it.workoutSet?.copy(exerciseName = name)) }
            }
        }
        if (session.isLoggedSet) {
            // Weight, reps, RPE and set type come from the logged set.
            viewModelScope.launch {
                sessionRepository.getLoggedSet(session.setLogId)?.let { logged ->
                    val set = logged.set
                    session.setPlace = logged.place
                    session.knownWeightKg = set.weightKg
                    session.knownReps = set.reps
                    session.knownRpe = set.rpe
                    session.knownStyleId = set.styleId
                    session.loggedSetMs = set.timestampMs
                    _uiState.update { it.copy(setType = set.setType) }
                }
            }
        }
        if (session.isReopen) saver.openSavedAnalysis(analyzer::runAnalysis, onNumbersShown = { analyzer.refreshResultLabel(); body.onNumbersShown() })
        viewModelScope.launch {
            val coach = runCatching { isCoachUseCase.execute() }.getOrDefault(false)
            _uiState.update { it.copy(isCoach = coach) }
        }
        viewModelScope.launch { resultStore.cleanUp() }
    }

    private companion object {
        const val WAS_OPEN = "wasOpen"
    }
}
