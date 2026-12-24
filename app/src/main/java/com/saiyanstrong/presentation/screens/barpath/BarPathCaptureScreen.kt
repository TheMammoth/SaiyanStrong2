package com.saiyanstrong.presentation.screens.barpath

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.barpath.scaleLabel

/**
 * The VBT flow: record (or import) a set → tap the marker → WATCH the marker tracked over playback
 * with its path highlighted (no scale needed) → optionally add a plate-scale + weight for real
 * velocity numbers → save. Watching the tracked playback is the immediate reward for marking the
 * bar and doubles as the tracking-verification tool; see SPEC.md.
 */
@Composable
fun BarPathCaptureScreen(
    onDone: () -> Unit,
    /** Active workout: the saved analysis for a (not yet saved) set. */
    onWorkoutLink: (WorkoutAnalysisLink) -> Unit = {},
    /** Active workout: the set takes the video's rep count. */
    onWorkoutRepsUpdate: (WorkoutRepsUpdate) -> Unit = {},
    /** Duo mode: clip A is handed over via [BarPathCaptureViewModel.prepareDuo]; [analysisB] -1 = same clip. */
    onOpenDuo: (analysisB: Long, repA: Int, repB: Int) -> Unit = { _, _, _ -> },
    viewModel: BarPathCaptureViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tipsDismissed by viewModel.tipsDismissed.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.saveFinished) {
        if (uiState.saveFinished) {
            uiState.workoutLink?.let(onWorkoutLink)
            onDone()
        }
    }
    LaunchedEffect(uiState.workoutRepsUpdate) {
        uiState.workoutRepsUpdate?.let { onWorkoutRepsUpdate(it); viewModel.onWorkoutRepsUpdateConsumed() }
    }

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

    // Frame scrubber — full-screen: pause on a floor frame and tap the plate hub.
    if (uiState.step == CaptureStep.PLAYER && uiState.videoPath != null) {
        BarPathTrackPlaybackContent(
            videoPath = uiState.videoPath!!,
            videoWidthPx = uiState.videoWidthPx,
            videoHeightPx = uiState.videoHeightPx,
            errorMessage = uiState.errorMessage,
            onSegmentTap = viewModel::onSegmentTap,
            rangeStartMs = uiState.trimStartMs,
            rangeEndMs = uiState.trimEndMs,
            onBack = if (uiState.videoDurationMs > 0) viewModel::onBackToTrim else null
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
                    isPr = uiState.isPr,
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
            onClose = onDone,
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
            onNext = viewModel::onConfirmTrim
        )
        return
    }

    Box(Modifier.fillMaxSize().background(MatteBlack)) {
        Column(Modifier.fillMaxSize()) {
            val fixing = uiState.step == CaptureStep.FIX_SCALE
            BackHandler(enabled = fixing, onBack = viewModel::onFixScaleCancel)
            ScreenHeader(title = if (fixing) "Fix plate size" else "Analyse a lift", onBack = if (fixing) viewModel::onFixScaleCancel else onDone)
            when (uiState.step) {
                CaptureStep.RECORDING -> RecordingStep(
                    isStandalone = viewModel.isStandalone,
                    tipsDismissed = tipsDismissed,
                    onDismissTips = viewModel::onDismissTips,
                    onFinished = viewModel::onRecordingFinished,
                    onGalleryVideoPicked = viewModel::onGalleryVideoPicked
                )
                CaptureStep.SCALE -> ScaleStep(
                    uiState = uiState,
                    isStandalone = viewModel.isStandalone,
                    onCircleChanged = viewModel::onScaleCircleChanged,
                    onRetapPlate = viewModel::onScaleRetap,
                    onTapAgain = { x, y -> viewModel.onSegmentTap(x, y, uiState.markMs ?: uiState.trimStartMs) },
                    onResetCircle = viewModel::onResetScaleCircle,
                    onPlateDiameterChanged = viewModel::onPlateDiameterChanged,
                    onWeightKgChanged = viewModel::onWeightKgChanged,
                    onRpeChanged = viewModel::onRpeChanged,
                    onSetTypeSelected = viewModel::onSetTypeSelected,
                    onStyleSelected = viewModel::onStyleSelected,
                    onConfirm = viewModel::onConfirmScale,
                    onBack = viewModel::onBackToPlayer
                )
                CaptureStep.FIX_SCALE -> ScaleStep(
                    uiState = uiState,
                    isStandalone = false,
                    onCircleChanged = viewModel::onScaleCircleChanged,
                    onRetapPlate = viewModel::onScaleRetap,
                    onTapAgain = { _, _ -> },
                    onResetCircle = viewModel::onResetScaleCircle,
                    onPlateDiameterChanged = viewModel::onPlateDiameterChanged,
                    onWeightKgChanged = {},
                    onRpeChanged = {},
                    onSetTypeSelected = {},
                    onStyleSelected = {},
                    onConfirm = viewModel::onFixScaleDone,
                    onBack = viewModel::onFixScaleCancel,
                    isFix = true
                )
                CaptureStep.PLAYER, CaptureStep.TRIM -> Unit // handled full-screen above
                CaptureStep.PROCESSING -> AnalysisProgressStep(
                    referenceFrame = uiState.calibrationFrame,
                    videoWidthPx = uiState.videoWidthPx,
                    videoHeightPx = uiState.videoHeightPx,
                    livePath = uiState.livePath,
                    currentPoint = uiState.currentPoint,
                    magnifier = uiState.magnifier,
                    currentlyLost = uiState.currentlyLost,
                    lostFrame = uiState.lostFrame,
                    framesProcessed = uiState.framesProcessed,
                    framesTotal = uiState.framesTotal,
                    analysisPhase = uiState.analysisPhase,
                    onRetap = viewModel::onRetapLost,
                    onCancel = viewModel::onCancelAnalysis
                )
                CaptureStep.RESULTS -> resultsContent(null) {}
                CaptureStep.ERROR -> ErrorStep(message = uiState.errorMessage, onRetry = viewModel::onRetry)
            }
        }

        if (uiState.isPreparingVideo) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = NeonGreen)
                    Spacer(Modifier.height(16.dp))
                    Text("Preparing video…", color = TextMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ErrorStep(message: String?, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message ?: "Something went wrong.", color = DangerRed, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onRetry) { Text("Try again") }
    }
}
