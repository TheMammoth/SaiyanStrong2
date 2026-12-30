package com.zudon.app.presentation.screens.barpath

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.components.HiddenShareCard
import com.zudon.app.presentation.components.ShareCardCapture
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.domain.model.PendingClip
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.screens.workout.ExercisePickerSheet
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/**
 * The VBT flow: record (or import) a set → trim → tap the plate → the app follows it and finds the biggest plate →
 * check the three pictures, plate size and weight → results → save.
 */
@Composable
fun BarPathCaptureScreen(
    onDone: () -> Unit,
    /** Active workout: the recording is there, and STOP was tapped at that time. A set that isn't ticked is logged now. */
    onFilmed: (stoppedMs: Long) -> Unit = {},
    /** Active workout: the set that is filmed. */
    clipSet: WorkoutClipSet? = null,
    /** Active workout: the saved analysis for a (not yet saved) set. */
    onWorkoutLink: (WorkoutAnalysisLink) -> Unit = {},
    /** Active workout: the set takes the video's rep count. */
    onWorkoutRepsUpdate: (WorkoutRepsUpdate) -> Unit = {},
    /** Duo mode: clip A is handed over via [BarPathCaptureViewModel.prepareDuo]; [analysisB] -1 = same clip. */
    onOpenDuo: (analysisB: Long, repA: Int, repB: Int) -> Unit = { _, _, _ -> },
    /** From Home: the next video that isn't analysed yet. */
    onNextClip: (PendingClip) -> Unit = {},
    viewModel: BarPathCaptureViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SideEffect { viewModel.clips.workoutSet = clipSet }
    LaunchedEffect(uiState.saveFinished) {
        if (uiState.saveFinished) {
            uiState.workoutLink?.let(onWorkoutLink)
            onDone()
        }
    }
    LaunchedEffect(uiState.workoutRepsUpdate) {
        uiState.workoutRepsUpdate?.let { onWorkoutRepsUpdate(it); viewModel.onWorkoutRepsUpdateConsumed() }
    }

    // Laid out only while its picture is being made.
    uiState.repCard?.let { card ->
        val capture = remember(card) { ShareCardCapture() }
        HiddenShareCard(capture, REP_CARD_WIDTH_PX, REP_CARD_HEIGHT_PX) { RepShareCard(card) }
        LaunchedEffect(card) { viewModel.onRepCardMade(capture.capture()) }
    }

    val film = remember { FilmState() }
    val workoutSet = uiState.workoutSet
    val answer = when {
        viewModel.isClip -> clipBackAnswer(uiState)
        workoutSet != null -> backAnswer(film.phase, uiState)
        viewModel.isStandalone -> standaloneBackAnswer(uiState)
        uiState.isChangingLift -> BackAnswer.WAIT
        else -> BackAnswer.LEAVE // a saved analysis
    }
    /** What Back asked; it goes away when that isn't the question any more. */
    var question by remember { mutableStateOf<BackAnswer?>(null) }
    LaunchedEffect(answer) { if (question != answer) question = null }
    if (workoutSet != null && question == answer) BackQuestion(
        answer, workoutSet,
        onStop = { film.isThrownAway = true; onDone() },
        onThrowAway = { viewModel.onThrowAway(); onDone() },
        onDismiss = { question = null }
    )
    var asksNewVideo by remember { mutableStateOf(false) }
    if (asksNewVideo) NewVideoQuestion(onNewVideo = viewModel::onNewVideo, onDismiss = { asksNewVideo = false })
    val onLeave = {
        when {
            uiState.showReplay -> viewModel.onHideReplay()
            answer == BackAnswer.LEAVE -> onDone()
            answer == BackAnswer.LATER -> viewModel.clips.onLater()
            answer == BackAnswer.KEEP -> viewModel.onLeaveClip()
            answer == BackAnswer.STEP_BACK -> viewModel.onStepBack()
            answer == BackAnswer.ASK_NEW_VIDEO -> asksNewVideo = true
            else -> question = answer
        }
    }
    // First, so the editors further down take Back before it.
    BackHandler(enabled = answer != BackAnswer.LEAVE, onBack = onLeave)

    Column(
        Modifier.fillMaxSize().background(LocalManga.current.paper)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        if (workoutSet != null && uiState.step != CaptureStep.RECORDING) RestStrip(viewModel.restSeconds)
        val next = uiState.nextClip
        if (next != null) NextClipStep(next.left, onNext = { onNextClip(next.clip) }, onDone = onDone)
        else Box(Modifier.weight(1f)) { CaptureSteps(uiState, film, onLeave, { asksNewVideo = true }, onFilmed, onOpenDuo, viewModel) }
    }
}

@Composable
private fun CaptureSteps(
    uiState: BarPathCaptureUiState,
    film: FilmState,
    onLeave: () -> Unit,
    onNewVideo: () -> Unit,
    onFilmed: (stoppedMs: Long) -> Unit,
    onOpenDuo: (analysisB: Long, repA: Int, repB: Int) -> Unit,
    viewModel: BarPathCaptureViewModel
) {
    val tipsDismissed by viewModel.tipsDismissed.collectAsStateWithLifecycle()
    val bodyTipsDismissed by viewModel.bodyTipsDismissed.collectAsStateWithLifecycle()
    /** Null = a set of the workout or a saved analysis. */
    val newVideo = onNewVideo.takeIf { viewModel.isStandalone && !viewModel.isClip }
    var showLiftPicker by rememberSaveable { mutableStateOf(false) }
    if (showLiftPicker) LiftPicker(viewModel, onDismiss = { showLiftPicker = false })
    uiState.liftQuestion?.let { LiftQuestionDialog(it, viewModel::onLiftAnswer, viewModel::onDismissLiftQuestion) }

    /** The rep Details is about, also after it was closed; null = the best one. New numbers start with the best one again. */
    var selectedRep by rememberSaveable(uiState.repResults) { mutableStateOf<Int?>(null) }

    // Replay (reached from Details), of the rep that is chosen there.
    val replayed = shownRep(uiState.repResults, selectedRep)
    if (uiState.showReplay && uiState.videoPath != null && replayed != null) {
        BarPathReplayContent(
            videoPath = uiState.videoPath!!,
            rep = replayed,
            title = if (uiState.repResults.size >= 2) "Replay, rep ${replayed.index}" else "Replay",
            level = uiState.confidence?.level ?: ConfidenceLevel.GREEN,
            videoWidthPx = uiState.videoWidthPx,
            videoHeightPx = uiState.videoHeightPx,
            timeOffsetMs = uiState.timeOffsetMs,
            onBack = viewModel::onHideReplay
        )
        return
    }

    // Pull-ups, chin-ups and dips — full-screen: the picture with straight arms, then the taps on it.
    val filmKind = uiState.filmKind
    if (uiState.step == CaptureStep.PLAYER && filmKind == null) return // it's being read, that takes a moment
    val onBackToTrim = if (uiState.videoDurationMs > 0) viewModel::onBackToTrim else null
    if (uiState.step == CaptureStep.PLAYER && filmKind?.isBody == true && uiState.videoPath != null) {
        StraightArmsStep(
            uiState.videoPath!!, filmKind, uiState.trimStartMs, uiState.trimEndMs, isReading = uiState.isReadingPicture, uiState.errorMessage,
            onUsePicture = viewModel.body::onUsePicture, onBack = onBackToTrim, onNewVideo = newVideo
        )
        return
    }
    val taps = uiState.bodyTaps
    if (uiState.step == CaptureStep.TAPS && filmKind != null && taps != null) {
        BodyTapsStep(
            taps, filmKind, uiState.firstArmCm, uiState.videoWidthPx, uiState.videoHeightPx, uiState.errorMessage,
            onPoint = viewModel.body::onPoint, onUndo = viewModel.body::onUndo, onFollow = viewModel.body::onFollow,
            onBack = viewModel::onBackToPlayer, onNewVideo = newVideo
        )
        return
    }

    // Frame scrubber — full-screen: pause near the start and tap the plate.
    if (uiState.step == CaptureStep.PLAYER && uiState.videoPath != null) {
        BarPathTrackPlaybackContent(
            videoPath = uiState.videoPath!!,
            videoWidthPx = uiState.videoWidthPx,
            videoHeightPx = uiState.videoHeightPx,
            errorMessage = uiState.errorMessage,
            isFindingPlate = uiState.isFindingPlate,
            onSegmentTap = viewModel::onSegmentTap,
            rangeStartMs = uiState.trimStartMs,
            rangeEndMs = uiState.trimEndMs,
            onBack = onBackToTrim,
            onNewVideo = newVideo
        )
        return
    }

    val resultsContent: @Composable (ResultPlayback?, ((LongRange) -> Unit)?) -> Unit = { playback, onPlayRep ->
        // Not over the video, but in a sheet or on a page of their own.
        CleanBoxes(false) { ResultDetails(
            uiState, selectedRep, positionMs = playback?.let { { it.positionMs } },
            ResultDetailsActions(
                onSelectRep = { selectedRep = it }, onPlayRep = onPlayRep,
                onChangeSpeedLossLimit = viewModel::onChangeVelocityLossTarget, onToggleFacing = viewModel::onToggleLifterFacing,
                onCoachSummary = viewModel::onCoachSummaryNeeded, onTogglePathColor = viewModel::onTogglePathColor,
                onReplay = viewModel::onShowReplay, onExportCsv = viewModel::onExportCsv,
                onShareRepCard = { viewModel.onShareRep(selectedRep) }, onSave = viewModel::onSave,
                onChangeLift = { showLiftPicker = true }, onDelete = viewModel::onDeleteAnalysis, onDismissNotice = viewModel::onDismissLiftNotice
            )
        ) }
    }

    // Results, video first — full-screen when there's a video to show.
    val resultReps = uiState.repResults.mapNotNull { it.analysis.metrics }
    if (uiState.step == CaptureStep.RESULTS && uiState.videoPath != null && resultReps.isNotEmpty() &&
        uiState.trackedSamples.size >= 2 && uiState.videoWidthPx > 0
    ) {
        val showsMoveHint by viewModel.posting.showsMoveHint.collectAsStateWithLifecycle()
        val playback = rememberResultPlayback(uiState.videoPath!!, uiState.trimStartMs, uiState.trimEndMs, uiState.timeOffsetMs)
        RepMismatchDialog(uiState.repMismatch, viewModel::onAcceptRepUpdate, viewModel::onDismissRepMismatch)
        VideoResultScreen(
            playback = playback,
            uiState = uiState,
            frameMs = remember(uiState.trackedSamples) { frameIntervalMs(uiState.trackedSamples) },
            canTrim = !uiState.isReopened && uiState.videoDurationMs > 0,
            canShare = uiState.trackedFrames.size >= 2,
            canSave = !uiState.isReopened,
            isSaving = uiState.isSaved,
            onClose = onLeave,
            onNewVideo = newVideo, keepsVideo = viewModel.isClip,
            onChangeLift = { showLiftPicker = true },
            onDismissLiftNotice = viewModel::onDismissLiftNotice,
            onTrim = viewModel::onReTrim,
            onPost = { viewModel.posting.onOpen(playback.positionMs) },
            onShareCard = { viewModel.onShareRep(selectedRep) },
            onSave = viewModel::onSave,
            onDelete = viewModel::onDeleteAnalysis,
            onDuo = viewModel::onOpenDuoPicker,
            onDismissAlert = viewModel::onDismissVelocityLossAlert,
            onTogglePathColor = viewModel::onTogglePathColor,
            onReport = viewModel::onReportProblem,
            onFixPlateSize = viewModel::onFixPlateSize,
            onTapAgain = viewModel.body::onTapAgain,
            onMoveNumbers = viewModel.posting::onMoveNumbers, showsMoveHint = showsMoveHint, onMoveHintSeen = viewModel.posting::onMoveHintSeen,
            postPage = uiState.postVideo?.let { post ->
                {
                    PostVideoSheet(
                        playback = playback, uiState = uiState, post = post,
                        onOptionsChanged = viewModel.posting::onOptionsChanged,
                        onExport = viewModel.posting::onExport,
                        onCancel = viewModel.posting::onCancel,
                        onClose = viewModel.posting::onClose,
                        onMoveNumbers = viewModel.posting::onMoveNumbers
                    )
                }
            },
            details = { onPlayRep -> resultsContent(playback, onPlayRep) }
        )
        if (uiState.showDuoPicker) {
            val best = remember(uiState.repResults) {
                uiState.repResults.indices.maxByOrNull { uiState.repResults[it].analysis.meanConcentricVelocityMs } ?: 0
            }
            DuoPickerSheet(
                repCount = uiState.repResults.size,
                defaultRep = best,
                candidates = uiState.duoCandidates,
                canCompareOthers = uiState.duoCanCompareOthers,
                onCompareReps = { ra, rb -> if (viewModel.prepareDuo()) onOpenDuo(-1L, ra, rb) },
                onCompareAnalysis = { id, ra -> if (viewModel.prepareDuo()) onOpenDuo(id, ra, -1) },
                onDismiss = viewModel::onDismissDuoPicker
            )
        }
        return
    }

    // Trim — full-screen: pick the part of the video to analyse.
    if (uiState.step == CaptureStep.TRIM && uiState.videoPath != null) {
        TrimStep(
            videoPath = uiState.videoPath!!,
            durationMs = uiState.videoDurationMs,
            startMs = uiState.trimStartMs,
            endMs = uiState.trimEndMs,
            thumbnails = uiState.trimThumbnails,
            isAutoTrimming = uiState.isAutoTrimming,
            autoTrimProgress = uiState.autoTrimProgress,
            message = uiState.trimMessage,
            onRangeChanged = viewModel::onTrimRangeChanged,
            onAuto = viewModel::onAutoTrim,
            onNext = viewModel::onConfirmTrim,
            onBack = onLeave,
            onNewVideo = newVideo
        )
        return
    }

    Box(Modifier.fillMaxSize().background(LocalManga.current.paper)) {
        Column(Modifier.fillMaxSize()) {
            val fixing = uiState.step == CaptureStep.FIX_SCALE
            BackHandler(enabled = fixing, onBack = viewModel::onFixScaleCancel)
            ScreenHeader(title = if (fixing) "Fix plate size" else uiState.workoutSet?.title ?: if (uiState.isVideoMissing) "Saved analysis" else "Analyse a lift", onBack = if (fixing) viewModel::onFixScaleCancel else onLeave) {
                val hasVideo = uiState.step == CaptureStep.SCALE || uiState.step == CaptureStep.BODY_CHECK || uiState.step == CaptureStep.PROCESSING || uiState.step == CaptureStep.RESULTS
                if (newVideo != null && hasVideo) NewVideoButton(newVideo, Modifier.padding(end = 12.dp), enabled = !uiState.isSaved)
            }
            when (uiState.step) {
                CaptureStep.RECORDING -> RecordingStep(
                    kind = filmKind ?: FilmKind.PLATE,
                    isStandalone = viewModel.isStandalone,
                    freeBytes = viewModel.clips::freeBytes,
                    tipsDismissed = if (filmKind?.isBody == true) bodyTipsDismissed else tipsDismissed,
                    onDismissTips = viewModel::onDismissTips,
                    film = film,
                    workoutSet = uiState.workoutSet,
                    // A plain call, so it also works with the phone locked right after STOP.
                    onFinished = { path, gyro, gravity, camera, videoStartNs, errorDetail ->
                        if (film.isThrownAway) viewModel.onRecordingThrownAway(path)
                        else {
                            val stoppedMs = film.stoppedMs ?: System.currentTimeMillis()
                            if (path != null) onFilmed(stoppedMs)
                            viewModel.onRecordingFinished(path, gyro, gravity, camera, videoStartNs, stoppedMs, stoppedMs - film.startedMs, errorDetail)
                        }
                    },
                    onGalleryVideoPicked = viewModel::onGalleryVideoPicked
                )
                CaptureStep.FILMED -> uiState.filmed?.let { filmed ->
                    uiState.workoutSet?.let {
                        FilmedStep(
                            it, filmed, uiState.isKeepingClip || uiState.isPreparingVideo, viewModel.clips::onLater, viewModel.clips::onAnalyseNow, viewModel.clips::onThrowAway
                        )
                    }
                }
                CaptureStep.SCALE, CaptureStep.FIX_SCALE -> PlateCheckStep(
                    uiState = uiState,
                    isStandalone = viewModel.isStandalone,
                    isFix = fixing,
                    onPictureTap = viewModel::onPictureTap,
                    onRemoveTap = viewModel::onRemoveTap,
                    onOutlineByHand = viewModel::onOutlineByHand,
                    onLineIsRight = viewModel::onLineIsRight,
                    onPlateDiameterChanged = viewModel::onPlateDiameterChanged,
                    onChangeLift = { showLiftPicker = true },
                    onWeightKgChanged = viewModel::onWeightKgChanged,
                    onRpeChanged = viewModel::onRpeChanged,
                    onSetTypeSelected = viewModel::onSetTypeSelected,
                    onStyleSelected = viewModel::onStyleSelected,
                    onConfirm = if (fixing) viewModel::onFixScaleDone else viewModel::onConfirmScale,
                    onBack = if (fixing) viewModel::onFixScaleCancel else viewModel::onBackToPlayer
                )
                CaptureStep.BODY_CHECK -> filmKind?.let {
                    BodyCheckStep(
                        uiState, it, viewModel.isStandalone, viewModel.body.style(),
                        onArmChanged = viewModel.body::onArmChanged, onSaveGrip = viewModel.body::onSaveGrip,
                        onChangeLift = { showLiftPicker = true }, onWeightKgChanged = viewModel::onWeightKgChanged, onRpeChanged = viewModel::onRpeChanged,
                        onSetTypeSelected = viewModel::onSetTypeSelected, onStyleSelected = viewModel::onStyleSelected,
                        onConfirm = viewModel.body::onConfirm, onBack = viewModel::onBackToPlayer
                    )
                }
                CaptureStep.PLAYER, CaptureStep.TRIM, CaptureStep.TAPS -> Unit // handled full-screen above
                CaptureStep.PROCESSING -> AnalysisProgressStep(
                    referenceFrame = uiState.calibrationFrame,
                    videoWidthPx = uiState.videoWidthPx,
                    videoHeightPx = uiState.videoHeightPx,
                    outline = uiState.followedOutline,
                    body = uiState.bodyTaps,
                    armCm = uiState.firstArmCm,
                    retapMessage = uiState.errorMessage,
                    livePath = uiState.livePath,
                    currentPoint = uiState.currentPoint,
                    magnifier = uiState.magnifier,
                    currentlyLost = uiState.currentlyLost,
                    lostFrame = uiState.lostFrame,
                    framesProcessed = uiState.framesProcessed,
                    framesTotal = uiState.framesTotal,
                    analysisPhase = uiState.analysisPhase,
                    isCheckingPlate = uiState.isCheckingPlate,
                    onRetap = { x, y -> if (taps != null) viewModel.body.onRetapLost(BodyPoint(x.toDouble(), y.toDouble())) else viewModel.onRetapLost(x, y) },
                    onCancel = viewModel::onBackToPlayer
                )
                CaptureStep.RESULTS -> {
                    RepMismatchDialog(uiState.repMismatch, viewModel::onAcceptRepUpdate, viewModel::onDismissRepMismatch)
                    resultsContent(null, null)
                }
                CaptureStep.ERROR -> ErrorStep(uiState.errorMessage, uiState.workoutSet, onRetry = viewModel::onRetry, onBack = onLeave)
            }
        }

        if (uiState.isPreparingVideo) {
            Box(
                Modifier.fillMaxSize().background(LocalManga.current.paper.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.cutBox("preparing", LocalManga.current.panel, LocalManga.current.ink).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(color = LocalManga.current.ink)
                    Text("Preparing video…", style = ZudonType.Heading, color = LocalManga.current.ink)
                }
            }
        }
    }
}

@Composable
private fun LiftPicker(viewModel: BarPathCaptureViewModel, onDismiss: () -> Unit) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val usage by viewModel.exerciseUsage.collectAsStateWithLifecycle()
    ExercisePickerSheet(exercises, usage, onExerciseSelected = { viewModel.onLiftPicked(it); onDismiss() }, onDismiss = onDismiss)
}

@Composable
private fun ErrorStep(message: String?, workoutSet: WorkoutSetUi?, onRetry: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WarningBox(message ?: "Something went wrong.", "video error")
        if (workoutSet != null) Text(
            if (workoutSet.isTicked) "${workoutSet.number.name} stays ticked." else "The set isn't ticked.",
            style = ZudonType.Heading, color = LocalManga.current.ink
        )
        MangaButton("Try again", onRetry, Modifier.fillMaxWidth())
        if (workoutSet != null) SecondaryButton("Back to the workout", onBack, Modifier.fillMaxWidth())
    }
}
