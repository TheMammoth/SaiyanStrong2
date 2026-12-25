package com.saiyanstrong.presentation.screens.barpath

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.screens.workout.ExercisePickerSheet
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.barpath.scaleLabel

/**
 * The VBT flow: record (or import) a set → trim → tap the plate → the app follows it and finds the biggest plate →
 * check the three pictures, plate size and weight → results → save.
 */
@Composable
fun BarPathCaptureScreen(
    onDone: () -> Unit,
    /** Active workout: the recording is there, and STOP was tapped at that time. A set that isn't ticked is logged now. */
    onFilmed: (stoppedMs: Long) -> Unit = {},
    /** Active workout: the saved analysis for a (not yet saved) set. */
    onWorkoutLink: (WorkoutAnalysisLink) -> Unit = {},
    /** Active workout: the set takes the video's rep count. */
    onWorkoutRepsUpdate: (WorkoutRepsUpdate) -> Unit = {},
    /** Duo mode: clip A is handed over via [BarPathCaptureViewModel.prepareDuo]; [analysisB] -1 = same clip. */
    onOpenDuo: (analysisB: Long, repA: Int, repB: Int) -> Unit = { _, _, _ -> },
    viewModel: BarPathCaptureViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.saveFinished) {
        if (uiState.saveFinished) {
            uiState.workoutLink?.let(onWorkoutLink)
            onDone()
        }
    }
    LaunchedEffect(uiState.workoutRepsUpdate) {
        uiState.workoutRepsUpdate?.let { onWorkoutRepsUpdate(it); viewModel.onWorkoutRepsUpdateConsumed() }
    }

    val film = remember { FilmState() }
    val workoutSet = uiState.workoutSet
    val answer = when {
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
        Box(Modifier.weight(1f)) { CaptureSteps(uiState, film, onLeave, { asksNewVideo = true }, onFilmed, onOpenDuo, viewModel) }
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
    /** Null = a set of the workout or a saved analysis. */
    val newVideo = onNewVideo.takeIf { viewModel.isStandalone }
    var showLiftPicker by rememberSaveable { mutableStateOf(false) }
    if (showLiftPicker) LiftPicker(viewModel, onDismiss = { showLiftPicker = false })
    uiState.liftQuestion?.let { LiftQuestionDialog(it, viewModel::onLiftAnswer, viewModel::onDismissLiftQuestion) }

    // Velocity-coloured replay (reached from RESULTS after GET VELOCITY NUMBERS).
    if (uiState.showReplay && uiState.videoPath != null) {
        BarPathReplayContent(
            videoPath = uiState.videoPath!!,
            frames = uiState.trackedFrames,
            videoWidthPx = uiState.videoWidthPx,
            videoHeightPx = uiState.videoHeightPx,
            analysis = uiState.analysis,
            onBack = viewModel::onHideReplay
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
            onBack = if (uiState.videoDurationMs > 0) viewModel::onBackToTrim else null,
            onNewVideo = newVideo
        )
        return
    }

    val resultsContent: @Composable (ResultPlayback?, (LongRange) -> Unit) -> Unit = { playback, onPlayRep ->
                ResultsStep(
                    analysis = uiState.analysis,
                    repResults = uiState.repResults,
                    confidence = uiState.confidence,
                    hasWeight = uiState.hasWeight,
                    scaleLabel = uiState.scaleLabel,
                    calibrationFrame = uiState.calibrationFrame,
                    trackedSamples = uiState.trackedSamples,
                    canReplay = uiState.trackedFrames.size >= 2 && uiState.videoPath != null &&
                        uiState.videoWidthPx > 0,
                    onReplay = viewModel::onShowReplay,
                    canShare = uiState.trackedFrames.size >= 2,
                    onShareRep = viewModel::onShareRep,
                    lifterFacesRight = uiState.lifterFacesRight,
                    onToggleFacing = viewModel::onToggleLifterFacing,
                    videoPath = uiState.videoPath,
                    videoWidthPx = uiState.videoWidthPx,
                    videoHeightPx = uiState.videoHeightPx,
                    trimStartMs = uiState.trimStartMs,
                    trimEndMs = uiState.trimEndMs,
                    coachSummaries = uiState.coachSummaries,
                    onCoachSummaryNeeded = viewModel::onCoachSummaryNeeded,
                    isCoach = uiState.isCoach,
                    coachSummaryLoading = uiState.coachSummaryLoading,
                    onExportCsv = viewModel::onExportCsv,
                    timeOffsetMs = uiState.timeOffsetMs,
                    prLabel = uiState.prLabel,
                    isReopened = uiState.isReopened,
                    isSaving = uiState.isSaved,
                    repMismatch = uiState.repMismatch,
                    onAcceptRepUpdate = viewModel::onAcceptRepUpdate,
                    onDismissRepMismatch = viewModel::onDismissRepMismatch,
                    onSave = viewModel::onSave,
                    playback = playback,
                    onPlayRep = onPlayRep,
                    pathColorBySpeed = uiState.pathColorBySpeed,
                    onTogglePathColor = viewModel::onTogglePathColor,
                    resultLabel = uiState.resultLabel,
                    changeVsLastTime = uiState.changeVsLastTime,
                    velocityLoss = uiState.velocityLoss,
                    velocityLossTargetPct = uiState.velocityLossTargetPct,
                    onChangeVelocityLossTarget = viewModel::onChangeVelocityLossTarget
                )
    }

    // Results, video first — full-screen when there's a video to show.
    val resultReps = uiState.repResults.mapNotNull { it.analysis.metrics }
    if (uiState.step == CaptureStep.RESULTS && uiState.videoPath != null && resultReps.isNotEmpty() &&
        uiState.trackedSamples.size >= 2 && uiState.videoWidthPx > 0
    ) {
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
            onNewVideo = newVideo,
            onChangeLift = { showLiftPicker = true },
            onDismissLiftNotice = viewModel::onDismissLiftNotice,
            onTrim = viewModel::onReTrim,
            onPost = { viewModel.posting.onOpen(playback.positionMs) },
            onShareCard = viewModel::onShareRep,
            onSave = viewModel::onSave,
            onDelete = viewModel::onDeleteAnalysis,
            onDuo = viewModel::onOpenDuoPicker,
            onDismissAlert = viewModel::onDismissVelocityLossAlert,
            onTogglePathColor = viewModel::onTogglePathColor,
            onReport = viewModel::onReportProblem,
            onFixPlateSize = viewModel::onFixPlateSize,
            postPage = uiState.postVideo?.let { post ->
                {
                    PostVideoSheet(
                        playback = playback, uiState = uiState, post = post,
                        onOptionsChanged = viewModel.posting::onOptionsChanged,
                        onExport = viewModel.posting::onExport,
                        onCancel = viewModel.posting::onCancel,
                        onClose = viewModel.posting::onClose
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

    Box(Modifier.fillMaxSize().background(MatteBlack)) {
        Column(Modifier.fillMaxSize()) {
            val fixing = uiState.step == CaptureStep.FIX_SCALE
            BackHandler(enabled = fixing, onBack = viewModel::onFixScaleCancel)
            ScreenHeader(title = if (fixing) "Fix plate size" else uiState.workoutSet?.title ?: "Analyse a lift", onBack = if (fixing) viewModel::onFixScaleCancel else onLeave) {
                val hasVideo = uiState.step == CaptureStep.SCALE || uiState.step == CaptureStep.PROCESSING || uiState.step == CaptureStep.RESULTS
                if (newVideo != null && hasVideo) NewVideoButton(newVideo, Modifier.padding(end = 12.dp), enabled = !uiState.isSaved)
            }
            when (uiState.step) {
                CaptureStep.RECORDING -> RecordingStep(
                    isStandalone = viewModel.isStandalone,
                    tipsDismissed = tipsDismissed,
                    onDismissTips = viewModel::onDismissTips,
                    film = film,
                    workoutSet = uiState.workoutSet,
                    // A plain call, so it also works with the phone locked right after STOP.
                    onFinished = { path, gyro, gravity, camera, videoStartNs, errorDetail ->
                        if (film.isThrownAway) viewModel.onRecordingThrownAway(path)
                        else {
                            if (path != null) onFilmed(film.stoppedMs ?: System.currentTimeMillis())
                            viewModel.onRecordingFinished(path, gyro, gravity, camera, videoStartNs, errorDetail)
                        }
                    },
                    onGalleryVideoPicked = viewModel::onGalleryVideoPicked
                )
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
                CaptureStep.PLAYER, CaptureStep.TRIM -> Unit // handled full-screen above
                CaptureStep.PROCESSING -> AnalysisProgressStep(
                    referenceFrame = uiState.calibrationFrame,
                    videoWidthPx = uiState.videoWidthPx,
                    videoHeightPx = uiState.videoHeightPx,
                    outline = uiState.followedOutline,
                    livePath = uiState.livePath,
                    currentPoint = uiState.currentPoint,
                    magnifier = uiState.magnifier,
                    currentlyLost = uiState.currentlyLost,
                    lostFrame = uiState.lostFrame,
                    framesProcessed = uiState.framesProcessed,
                    framesTotal = uiState.framesTotal,
                    analysisPhase = uiState.analysisPhase,
                    onRetap = viewModel::onRetapLost,
                    onCancel = viewModel::onBackToPlayer
                )
                CaptureStep.RESULTS -> resultsContent(null) {}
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
                    Text("Preparing video…", style = SaiyanType.Heading, color = LocalManga.current.ink)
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
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message ?: "Something went wrong.", style = SaiyanType.Body, color = DangerRed, textAlign = TextAlign.Center)
        if (workoutSet != null) Text(
            if (workoutSet.isTicked) "Set ${workoutSet.setNumber} stays ticked." else "The set isn't ticked.",
            style = SaiyanType.Heading, color = LocalManga.current.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp)
        )
        Spacer(Modifier.height(16.dp))
        MangaButton("Try again", onRetry, Modifier.fillMaxWidth())
        if (workoutSet != null) SecondaryButton("Back to the workout", onBack, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
}
