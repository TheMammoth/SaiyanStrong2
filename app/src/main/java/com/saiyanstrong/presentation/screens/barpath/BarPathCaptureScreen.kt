package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.BuildConfig

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.BarPathAnalysis
import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.presentation.components.PrBadge
import com.saiyanstrong.presentation.components.SetTypeChips
import com.saiyanstrong.presentation.components.StyleChoiceRow
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.GyroTimeline
import com.saiyanstrong.domain.util.MeasurementConfidence
import com.saiyanstrong.domain.util.MetricKind
import com.saiyanstrong.domain.util.REASON_PHONE_MOVED
import com.saiyanstrong.presentation.components.RpeBottomSheet
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.util.barpath.BarPathVideoRecorder
import com.saiyanstrong.util.barpath.metersPerPixel
import com.saiyanstrong.util.barpath.scaleLabel
import kotlin.math.abs
import kotlin.math.hypot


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
            onShare = viewModel::onShareRep,
            onSave = viewModel::onSave,
            onDelete = viewModel::onDeleteAnalysis,
            onDuo = viewModel::onOpenDuoPicker,
            onDismissAlert = viewModel::onDismissVelocityLossAlert,
            onReport = viewModel::onReportProblem,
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
            ScreenHeader(title = "Analyse a lift", onBack = onDone)
            when (uiState.step) {
                CaptureStep.RECORDING -> RecordingStep(
                    isStandalone = viewModel.isStandalone,
                    tipsDismissed = tipsDismissed,
                    onDismissTips = viewModel::onDismissTips,
                    onFinished = viewModel::onRecordingFinished,
                    onGalleryVideoPicked = viewModel::onGalleryVideoPicked,
                    onCalibrated = viewModel::onMarkerCalibrated
                )
                CaptureStep.SCALE -> ScaleStep(
                    uiState = uiState,
                    isStandalone = viewModel.isStandalone,
                    onCircleChanged = viewModel::onScaleCircleChanged,
                onRetapPlate = viewModel::onScaleRetap,
                    onResetCircle = viewModel::onResetScaleCircle,
                    onPlateDiameterChanged = viewModel::onPlateDiameterChanged,
                    onWeightKgChanged = viewModel::onWeightKgChanged,
                    onRpeChanged = viewModel::onRpeChanged,
                    onSetTypeSelected = viewModel::onSetTypeSelected,
                    onStyleSelected = viewModel::onStyleSelected,
                    onConfirm = viewModel::onConfirmScale,
                    onBack = viewModel::onBackToPlayer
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
private fun RecordingStep(
    isStandalone: Boolean,
    tipsDismissed: Boolean,
    onDismissTips: () -> Unit,
    onFinished: (String?, GyroTimeline?, Double, Double, Long, String?) -> Unit,
    onGalleryVideoPicked: (Uri) -> Unit,
    onCalibrated: (com.saiyanstrong.util.barpath.MarkerColorProfile) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val recorder = remember { BarPathVideoRecorder() }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }
    LaunchedEffect(Unit) { if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }

    var isRecording by remember { mutableStateOf(false) }
    // bindCamera() is async — gate RECORD on real bind completion, not permission alone, so a fast
    // tap can't fire startRecording() before videoCapture is set and hit a spurious "failed".
    var isCameraBound by remember { mutableStateOf(false) }
    var showCamera by remember { mutableStateOf(!isStandalone) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onGalleryVideoPicked) }

    val snackbarHostState = remember { SnackbarHostState() }
    var snackbarMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            snackbarMessage = null
        }
    }

    // Pre-record marker calibration ("train the marker"): live Preview+Analysis session, tap the
    // marker → mask/region overlay + clash warning, START RECORDING gated on a stable lock. On
    // transition, the recording camera (Preview+Video) rebinds on the same PreviewView.
    var calibrating by remember { mutableStateOf(true) }
    var calib by remember { mutableStateOf<com.saiyanstrong.util.barpath.CalibrationFrameResult?>(null) }
    var previewRef by remember { mutableStateOf<PreviewView?>(null) }
    var tapFlash by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(tapFlash) { if (tapFlash != null) { kotlinx.coroutines.delay(700); tapFlash = null } }
    LaunchedEffect(calibrating) {
        if (!calibrating) {
            previewRef?.let { pv ->
                isCameraBound = false
                recorder.bindCamera(
                    context, lifecycleOwner, pv,
                    onError = { snackbarMessage = it }, onBound = { isCameraBound = true }
                )
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Attach a bright, distinctly-colored marker to the bar. Point the camera so the full range of motion stays in frame.",
                color = TextMuted, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            if (!tipsDismissed) {
                BarPathTipsCard(onDismiss = onDismissTips, modifier = Modifier.padding(bottom = 12.dp))
            }
            if (isStandalone) {
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showCamera = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (showCamera) NeonGreen else TextMuted)
                    ) { Text("Record", fontSize = 13.sp, fontWeight = FontWeight.Black) }
                    OutlinedButton(
                        onClick = {
                            showCamera = false
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (!showCamera) NeonGreen else TextMuted)
                    ) { Text("Import from gallery", fontSize = 13.sp, fontWeight = FontWeight.Black) }
                }
            }
            if (!showCamera) return@Column

            if (calibrating) {
                calib?.advice?.let { CalibrationAdviceBanner(it, modifier = Modifier.padding(bottom = 8.dp)) }
            }

            if (hasPermission) {
                Box(Modifier.fillMaxWidth().height(360.dp)) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).also { previewView ->
                                previewRef = previewView
                                // Start in CALIBRATION (Preview + Analysis). Recording rebinds this
                                // same PreviewView once the marker is locked (LaunchedEffect above).
                                recorder.bindCalibration(
                                    ctx, lifecycleOwner, previewView,
                                    onResult = { calib = it },
                                    onError = { msg -> snackbarMessage = msg }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (calibrating) {
                        CalibrationOverlay(
                            result = calib,
                            tapFlash = tapFlash,
                            modifier = Modifier.fillMaxSize().pointerInput(previewRef) {
                                detectTapGestures { offset ->
                                    previewRef?.let { pv ->
                                        val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                                        recorder.requestCalibrationSample(point.x, point.y)
                                        tapFlash = offset
                                    }
                                }
                            }
                        )
                    }
                }
            } else {
                Box(
                    Modifier.fillMaxWidth().height(360.dp).background(SaiyanGray),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Camera permission required", color = TextMuted, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(16.dp))

            if (calibrating) {
                CalibrationControls(
                    result = calib,
                    onRetap = { recorder.resetCalibration(); calib = null },
                    onStartRecording = {
                        calib?.profile?.let(onCalibrated)
                        calibrating = false
                    }
                )
            } else {
                OutlinedButton(
                    onClick = {
                        if (!isRecording) {
                            isRecording = true
                            recorder.startRecording(context) { path, timeline, focal, sensor, startUptime, errorDetail ->
                                onFinished(path, timeline, focal, sensor, startUptime, errorDetail)
                                isRecording = false
                            }
                        } else {
                            recorder.stopRecording()
                        }
                    },
                    enabled = hasPermission && (isRecording || isCameraBound),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isRecording) DangerRed else NeonGreen)
                ) {
                    Text(
                        if (isRecording) "STOP" else if (isCameraBound) "RECORD" else "STARTING CAMERA…",
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun BarPathTipsCard(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    ArmorCard(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Before you film", style = SaiyanType.Heading, color = TextHigh, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Got it", style = SaiyanType.Body, color = LocalSaiyanAccent.current) }
        }
        listOf(
            "Film from the side, with the phone level with the bar.",
            "Keep the phone still: a tripod, or leaned against something.",
            "Keep one whole plate in view for the full lift. It sets the scale.",
            "Use good light, and keep people and racks out of the way of the plate."
        ).forEach { tip ->
            Row(Modifier.padding(top = 8.dp)) {
                Box(Modifier.padding(top = 7.dp).size(6.dp).background(LocalSaiyanAccent.current, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(tip, style = SaiyanType.Body, color = TextMuted)
            }
        }
    }
}

/**
 * The live calibration overlay drawn over the camera preview: the detected marker region glows
 * green, background clashes of the same color glow red, and a white flash marks the last tap. This
 * IS the "see it isolate" feedback — a marker that lights up cleanly with a dark background tracks
 * well; red patches elsewhere mean the color clashes.
 *
 * Regions are in normalized [0,1] analysis-frame coords; they're scaled onto the preview box
 * assuming Preview and ImageAnalysis share a crop (the known CameraX caveat, unverified on device).
 */
@Composable
private fun CalibrationOverlay(
    result: com.saiyanstrong.util.barpath.CalibrationFrameResult?,
    tapFlash: Offset?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        result?.clashRegions?.forEach { r ->
            drawRect(
                color = DangerRed.copy(alpha = 0.30f),
                topLeft = Offset(r.nx * size.width, r.ny * size.height),
                size = Size(r.nw * size.width, r.nh * size.height)
            )
        }
        result?.markerRegion?.let { r ->
            val topLeft = Offset(r.nx * size.width, r.ny * size.height)
            val boxSize = Size(r.nw * size.width, r.nh * size.height)
            drawRect(color = NeonGreen.copy(alpha = 0.30f), topLeft = topLeft, size = boxSize)
            drawRect(color = NeonGreen, topLeft = topLeft, size = boxSize, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
        }
        tapFlash?.let { drawCircle(color = TextHigh, radius = 26f, center = it, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)) }
    }
}

/** Maps a nameable palette colour to a representative swatch colour for the recommendation UI.
 * These are data swatches (showing which real-world colour to use), not theme chrome — a fixed,
 * intentional mapping, not a hardcoded-colour rule violation. */
private fun swatchColor(name: String): Color = when (name) {
    "Blue" -> Color(0xFF2979FF)
    "Purple" -> Color(0xFFAA00FF)
    "Magenta" -> Color(0xFFFF00AA)
    "Cyan" -> Color(0xFF00E5FF)
    "Orange" -> Color(0xFFFF9100)
    "Red" -> Color(0xFFFF1744)
    "Yellow" -> Color(0xFFFFEA00)
    "Green" -> Color(0xFF00E676)
    else -> TextHigh
}

/** The "read the room" banner: which marker colour to use here (most absent from the scene) and
 * which to avoid (already present). Live on the calibrate screen, before/regardless of any tap. */
@Composable
private fun CalibrationAdviceBanner(
    advice: com.saiyanstrong.util.barpath.MarkerAdvice,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().background(Armor, ArmorShapeSmall).padding(10.dp)
    ) {
        Text(
            "Best marker colour here", color = PowerAmber, fontSize = 13.sp,
            fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            advice.recommended.forEach { c -> ColourSwatch(c.name, big = true) }
        }
        if (advice.avoid.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("avoid:", color = TextMuted, fontSize = 13.sp)
                advice.avoid.forEach { c -> ColourSwatch(c.name, big = false) }
            }
        }
    }
}

@Composable
private fun ColourSwatch(name: String, big: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(if (big) 16.dp else 11.dp)) {
            drawCircle(color = swatchColor(name))
        }
        Spacer(Modifier.size(5.dp))
        Text(
            name, color = TextHigh.copy(alpha = if (big) 0.9f else 0.5f),
            fontSize = if (big) 13.sp else 11.sp,
            fontWeight = if (big) FontWeight.Black else FontWeight.Normal
        )
    }
}

/** Status + RE-TAP + START RECORDING for the calibration step. START enables only on a stable lock;
 * the clash warning + marker grade are advisory (do not block recording), per SPEC.md. */
@Composable
private fun CalibrationControls(
    result: com.saiyanstrong.util.barpath.CalibrationFrameResult?,
    onRetap: () -> Unit,
    onStartRecording: () -> Unit
) {
    val hasProfile = result?.profile != null
    val locked = result?.locked == true
    val status = when {
        !hasProfile -> "Point at your marker and tap it to train the color."
        !locked -> "Locking on… hold steady."
        else -> "Marker locked ✓ — ready to record."
    }
    val topPick = result?.advice?.recommended?.firstOrNull()?.name
    Column(Modifier.fillMaxWidth()) {
        Text(
            status,
            color = if (locked) NeonGreen else PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        result?.markerGrade?.let { grade ->
            val (label, color) = when (grade) {
                com.saiyanstrong.util.barpath.MarkerGrade.GOOD -> "Marker: GOOD ✓ — stands out from the scene" to NeonGreen
                com.saiyanstrong.util.barpath.MarkerGrade.OK -> "Marker: OK — usable, but not ideal" to PowerAmber
                com.saiyanstrong.util.barpath.MarkerGrade.BAD ->
                    ("Marker: BAD — clashes with the scene" + (topPick?.let { ", try $it" } ?: "")) to DangerRed
            }
            Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 8.dp))
        }
        if (result?.clash == true) {
            Text(
                "⚠ This color also shows up in the background (red). Move it out of frame or use a different marker color.",
                color = DangerRed, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRetap, enabled = hasProfile, modifier = Modifier.weight(1f)) {
                Text("Re-tap", fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
            SaiyanButton(onClick = onStartRecording, enabled = locked, modifier = Modifier.weight(1f)) {
                Text("Start recording", fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
    }
}

/** Optional scale step (reached from playback via GET VELOCITY NUMBERS): tap two plate edges +
 * reference length + weight, then ANALYZE the already-tracked samples. */
@Composable
private fun ScaleStep(
    uiState: BarPathCaptureUiState,
    isStandalone: Boolean,
    onCircleChanged: (PlateSelectionUi) -> Unit,
    onRetapPlate: (Float, Float) -> Unit,
    onResetCircle: () -> Unit,
    onPlateDiameterChanged: (String) -> Unit,
    onWeightKgChanged: (String) -> Unit,
    onRpeChanged: (Float?) -> Unit,
    onSetTypeSelected: (SetType) -> Unit,
    onStyleSelected: (Long) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit
) {
    var showRpeSheet by remember { mutableStateOf(false) }
    val frame = uiState.calibrationFrame
    val circle = uiState.scaleCircle
    val latestCircle by rememberUpdatedState(circle)
    var boxWidthPx by remember { mutableStateOf(1f) }
    var boxHeightPx by remember { mutableStateOf(1f) }
    val plateCm = uiState.plateDiameterCm.replace(',', '.').toDoubleOrNull()
    val liveScale = if (circle != null && circle.diameterVideo > 0f && plateCm != null && plateCm > 0.0) {
        scaleLabel(metersPerPixel(plateDiameterMeters = plateCm / 100.0, diameterPx = circle.diameterVideo.toDouble()))
    } else null

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text(
            "Confirm the plate: the green outline must sit on its OUTER rim (the biggest plate). " +
                "Tap a dashed circle to pick it, or tap the plate to find it again. " +
                "Drag the side dots for width, top/bottom dots for height, inside to move.",
            color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        if (frame != null) {
            val candidates = uiState.plateCandidates
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        // Height-first so a portrait frame is sized to fit inside 460 dp instead of
                        // overflowing onto the fields below.
                        .heightIn(max = 460.dp)
                        .aspectRatio(frame.width.toFloat() / frame.height.toFloat(), matchHeightConstraintsFirst = true)
                        .clipToBounds()
                        .onSizeChanged { size -> boxWidthPx = size.width.toFloat(); boxHeightPx = size.height.toFloat() }
                        .pointerInput(frame, candidates) {
                            detectTapGestures { tap ->
                                val toVideo = frame.width / boxWidthPx
                                val vx = tap.x * toVideo
                                val vy = tap.y * frame.height / boxHeightPx
                                val grab = EDGE_GRAB_DP.dp.toPx() * toVideo
                                val picked = candidateRimAt(candidates, vx, vy, grab)
                                if (picked != null) onCircleChanged(candidates[picked]) else onRetapPlate(vx, vy)
                            }
                        }
                        .pointerInput(frame) {
                            var grab: OutlineGrab? = null
                            detectDragGestures(
                                onDragStart = { start ->
                                    val c = latestCircle
                                    val toVideo = frame.width / boxWidthPx
                                    grab = c?.let {
                                        outlineGrabAt(
                                            it, start.x * toVideo, start.y * frame.height / boxHeightPx,
                                            EDGE_GRAB_DP.dp.toPx() * toVideo
                                        )
                                    }
                                },
                                onDragEnd = { grab = null },
                                onDragCancel = { grab = null },
                                onDrag = { change, delta ->
                                    val c = latestCircle
                                    val g = grab
                                    if (c != null && g != null) {
                                        change.consume()
                                        val sx = frame.width / boxWidthPx
                                        val sy = frame.height / boxHeightPx
                                        onCircleChanged(
                                            dragOutline(c, g, change.position.x * sx, change.position.y * sy, delta.x * sx, delta.y * sy)
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    Image(bitmap = frame.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                    Canvas(Modifier.fillMaxSize()) {
                        val sx = size.width / frame.width
                        val sy = size.height / frame.height
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx()))
                        candidates.forEach { cand ->
                            drawCircle(
                                TextMuted, radius = cand.diameterVideo / 2f * sx,
                                center = Offset(cand.centerXVideo * sx, cand.centerYVideo * sy),
                                style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
                            )
                        }
                        if (circle != null) {
                            val center = Offset(circle.centerXVideo * sx, circle.centerYVideo * sy)
                            val rx = circle.diameterVideo / 2f * sx
                            val ry = circle.heightVideo / 2f * sy
                            drawOval(
                                NeonGreen, topLeft = Offset(center.x - rx, center.y - ry), size = Size(2 * rx, 2 * ry),
                                style = Stroke(width = 3.dp.toPx())
                            )
                            // The horizontal diameter is the scale.
                            drawLine(
                                NeonGreen.copy(alpha = 0.6f), Offset(center.x - rx, center.y), Offset(center.x + rx, center.y),
                                strokeWidth = 1.5.dp.toPx()
                            )
                            val handle = 9.dp.toPx()
                            drawCircle(NeonGreen, radius = handle, center = Offset(center.x - rx, center.y))
                            drawCircle(NeonGreen, radius = handle, center = Offset(center.x + rx, center.y))
                            drawCircle(PowerAmber, radius = handle * 0.8f, center = Offset(center.x, center.y - ry))
                            drawCircle(PowerAmber, radius = handle * 0.8f, center = Offset(center.x, center.y + ry))
                        }
                    }
                    liveScale?.let {
                        Text(
                            it, color = TextMuted, fontSize = 13.sp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text("◀ Other frame", fontSize = 13.sp)
                }
                OutlinedButton(onClick = onResetCircle, modifier = Modifier.weight(1f)) {
                    Text("Reset outline", fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text("Plate size", style = SaiyanType.Heading, color = TextHigh)
        Text(
            "Bumpers and 20/25 kg plates are 45 cm. Steel plates: 15 kg 40 cm, 10 kg 32.5 cm, 5 kg 23 cm.",
            style = SaiyanType.Small, color = TextMuted
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PLATE_PRESETS_CM.forEach { cm ->
                SaiyanChip(
                    text = "$cm cm",
                    selected = uiState.plateDiameterCm.replace(',', '.').toDoubleOrNull() == cm.toDouble(),
                    onClick = { onPlateDiameterChanged(cm) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = uiState.plateDiameterCm,
            onValueChange = onPlateDiameterChanged,
            label = { Text("Other size (cm)", style = SaiyanType.Small) },
            singleLine = true,
            textStyle = SaiyanType.Body,
            shape = ChipShape,
            colors = saiyanFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (isStandalone) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = uiState.weightKgInput,
                onValueChange = onWeightKgChanged,
                label = { Text("Weight lifted (kg)", style = SaiyanType.Small) },
                singleLine = true,
                textStyle = SaiyanType.Body,
                shape = ChipShape,
                colors = saiyanFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            // Optional — only used by the Coach summary (speed vs how hard it felt).
            OutlinedButton(onClick = { showRpeSheet = true }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    uiState.rpe?.let { "RPE ${formatRpe(it)}" } ?: "+ RPE (optional)",
                    fontSize = 13.sp, color = if (uiState.rpe != null) NeonGreen else TextMuted
                )
            }
            if (showRpeSheet) {
                RpeBottomSheet(
                    currentRpe = uiState.rpe,
                    onSelect = { onRpeChanged(it); showRpeSheet = false },
                    onDismiss = { showRpeSheet = false }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Set type", style = SaiyanType.Heading, color = TextHigh)
        Spacer(Modifier.height(6.dp))
        SetTypeChips(selected = uiState.setType, onSelect = onSetTypeSelected)

        if (isStandalone && uiState.liftStyles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Style", style = SaiyanType.Heading, color = TextHigh)
            Spacer(Modifier.height(6.dp))
            StyleChoiceRow(uiState.liftStyles, uiState.styleChoice, onStyleSelected)
        }

        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SaiyanButton(onClick = onConfirm, modifier = Modifier.weight(1f)) {
                Text("Analyze", fontWeight = FontWeight.Black)
            }
        }
        Text(PRIVACY_NOTE, color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))

        uiState.errorMessage?.let {
            Text(it, color = DangerRed, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Common plate diameters (cm): bumpers and 20/25 kg plates, then steel 15 / 10 / 5 kg. */
private val PLATE_PRESETS_CM = listOf("45", "40", "32.5", "23")

@Composable
private fun saiyanFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalSaiyanAccent.current,
    unfocusedBorderColor = Hairline,
    focusedTextColor = TextHigh,
    unfocusedTextColor = TextHigh,
    focusedContainerColor = ArmorRaised,
    unfocusedContainerColor = ArmorRaised,
    focusedLabelColor = LocalSaiyanAccent.current,
    unfocusedLabelColor = TextMuted,
    cursorColor = LocalSaiyanAccent.current
)

/** How close (dp) to the circle's edge a drag must start to resize it. */
private const val EDGE_GRAB_DP = 28


@Composable
private fun ResultsStep(
    analysis: BarPathAnalysis?,
    repResults: List<RepResult> = emptyList(),
    confidence: MeasurementConfidence? = null,
    hasWeight: Boolean = true,
    scaleLabel: String? = null,
    calibrationFrame: Bitmap? = null,
    trackedSamples: List<BarPathSample> = emptyList(),
    canReplay: Boolean = false,
    onReplay: () -> Unit = {},
    canShare: Boolean = false,
    onShareRep: () -> Unit = {},
    lifterFacesRight: Boolean = true,
    onToggleFacing: () -> Unit = {},
    videoPath: String? = null,
    videoWidthPx: Int = 0,
    videoHeightPx: Int = 0,
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    coachSummaries: Map<Int, String> = emptyMap(),
    onCoachSummaryNeeded: (Int) -> Unit = {},
    isCoach: Boolean = false,
    coachSummaryLoading: Boolean = false,
    onExportCsv: () -> Unit = {},
    timeOffsetMs: Long = 0L,
    isPr: Boolean = false,
    isReopened: Boolean = false,
    isSaving: Boolean = false,
    repMismatch: Pair<Int, Int>? = null,
    onAcceptRepUpdate: () -> Unit = {},
    onDismissRepMismatch: () -> Unit = {},
    onSave: () -> Unit,
    velocityLoss: Double? = null,
    velocityLossTargetPct: Int = 20,
    onChangeVelocityLossTarget: (Int) -> Unit = {},
    /** Set when shown in the video-first screen's DETAILS sheet: charts follow this playback, the
     * player / share / save live on the video screen instead. */
    playback: ResultPlayback? = null,
    /** Sheet only — tapping a rep plays just that rep on the video. */
    onPlayRep: (LongRange) -> Unit = {},
    pathColorBySpeed: Boolean = true,
    onTogglePathColor: () -> Unit = {},
) {
    if (analysis == null) return
    if (playback == null) RepMismatchDialog(repMismatch, onAcceptRepUpdate, onDismissRepMismatch)
    val isSet = repResults.size >= 2
    // Which rep's details are shown: the best rep until the user taps another one.
    var selectedIndex by remember(repResults) { mutableStateOf<Int?>(null) }
    val selected = repResults.firstOrNull { it.index == selectedIndex }
    // The rep whose details are on screen (best rep until another is tapped) — its Coach summary.
    val shownRep = selected ?: repResults.maxByOrNull { it.analysis.meanConcentricVelocityMs }
    val level = confidence?.level ?: ConfidenceLevel.GREEN
    var showConfidenceSheet by remember { mutableStateOf(false) }
    if (showConfidenceSheet && confidence != null) {
        ConfidenceSheet(confidence, onDismiss = { showConfidenceSheet = false })
    }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            if (confidence != null) ConfidenceChip(level, onClick = { showConfidenceSheet = true })
            if (isPr) {
                Spacer(Modifier.width(8.dp))
                PrBadge()
            }
        }
        scaleLabel?.let {
            Text(
                "Scale: $it", color = TextMuted, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        val repMetrics = repResults.mapNotNull { it.analysis.metrics }
        if (playback != null && repMetrics.isNotEmpty()) {
            ResultCharts(repMetrics, playback.positionMs, level, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        } else if (calibrationFrame != null && trackedSamples.size >= 2) {
            Text(
                "TRACKED PATH — should follow the bar in a clean line", color = PowerAmber, fontSize = 13.sp,
                fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 6.dp)
            )
            TrackedPathPreview(
                frame = calibrationFrame,
                samples = trackedSamples,
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
            )
            Spacer(Modifier.height(16.dp))
        }
        // Coach tier only, under the charts. Hidden unless a summary actually arrived.
        val coachSummary = shownRep?.let { coachSummaries[it.index] }
        if (shownRep != null && coachSummary != null) {
            CoachSummaryCard(
                title = if (isSet) "COACH SUMMARY — REP ${shownRep.index}" else "COACH SUMMARY",
                summary = coachSummary
            )
            Spacer(Modifier.height(16.dp))
        } else if (shownRep != null && isCoach && level != ConfidenceLevel.RED) {
            // Nothing is sent until the user asks: the rep's numbers (no video) go to the summary function.
            OutlinedButton(onClick = { onCoachSummaryNeeded(shownRep.index) }, enabled = !coachSummaryLoading, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (coachSummaryLoading) "GETTING COACH SUMMARY…" else if (isSet) "GET COACH SUMMARY — REP ${shownRep.index}" else "GET COACH SUMMARY",
                    color = PowerAmber, fontWeight = FontWeight.Black
                )
            }
            Text("Sends this rep's numbers (no video) to make the summary.", color = TextMuted, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
        }
        if (isSet) {
            SetResultsSection(repResults, selectedIndex = selected?.index, level = level, velocityLoss = velocityLoss, onSelect = { index ->
                selectedIndex = index
                if (playback != null) repResults.firstOrNull { it.index == index }?.analysis?.metrics?.let { onPlayRep(repPlayRange(it)) }
            })
            Spacer(Modifier.height(16.dp))
            Text(
                "Best rep", color = PowerAmber, fontSize = 13.sp,
                fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        ConfidenceMetricRow("Peak velocity", "${formatSpeed(analysis.peakVelocityMs)} m/s", MetricKind.VELOCITY, level)
        ConfidenceMetricRow(
            "Mean concentric velocity", "${formatSpeed(analysis.meanConcentricVelocityMs)} m/s", MetricKind.VELOCITY, level
        )
        ConfidenceMetricRow("Zone", analysis.velocityZone.label, MetricKind.VELOCITY, level)
        ConfidenceMetricRow("Peak power", "%.0f W".format(analysis.peakPowerWatts), MetricKind.POWER, level, hasWeight)
        ConfidenceMetricRow("Mean power", "%.0f W".format(analysis.meanPowerWatts), MetricKind.POWER, level, hasWeight)
        ConfidenceMetricRow("Range of motion", "%.1f cm".format(analysis.rangeOfMotionCm), MetricKind.HEIGHT, level)
        ConfidenceMetricRow("Bar path deviation", "%.1f cm".format(analysis.barPathDeviationCm), MetricKind.HEIGHT, level)
        (selected?.analysis ?: analysis).metrics?.let { metrics ->
            RepDetailsSection(
                title = selected?.let { "REP ${it.index} DETAILS" } ?: if (isSet) "BEST REP DETAILS" else "REP DETAILS",
                metrics = metrics, level = level, lifterFacesRight = lifterFacesRight, onToggleFacing = onToggleFacing
            )
        }

        if (playback != null && isSet) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Target speed loss (this lift)", color = TextHigh, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { onChangeVelocityLossTarget(-5) }) { Text("−", color = NeonGreen, fontWeight = FontWeight.Black) }
                Text("$velocityLossTargetPct%", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
                TextButton(onClick = { onChangeVelocityLossTarget(5) }) { Text("+", color = NeonGreen, fontWeight = FontWeight.Black) }
            }
        }
        if (playback != null) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onTogglePathColor).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Path colour", color = TextHigh, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(
                    if (pathColorBySpeed) "SPEED" else "SINGLE COLOUR", color = NeonGreen, fontSize = 13.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        if (canReplay) {
            OutlinedButton(onClick = onReplay, modifier = Modifier.fillMaxWidth()) {
                Text("▶ Replay with bar path", fontWeight = FontWeight.Black, color = NeonGreen)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (canShare && playback == null) {
            OutlinedButton(onClick = onShareRep, modifier = Modifier.fillMaxWidth()) {
                Text("Share rep card", fontWeight = FontWeight.Black, color = PowerAmber)
            }
            Spacer(Modifier.height(8.dp))
        }
        // Debug builds only: every tracked frame as CSV (positions, confidence, homography, height, speed).
        if (BuildConfig.DEBUG && trackedSamples.isNotEmpty()) {
            TextButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) {
                Text("Export CSV (debug)", fontSize = 13.sp, color = TextMuted)
            }
        }
        if (!isReopened && playback == null) {
            SaiyanButton(onClick = onSave, enabled = !isSaving, modifier = Modifier.fillMaxWidth()) {
                Text(if (isSaving) "SAVING…" else "SAVE TO SET  >>>", fontWeight = FontWeight.Black)
            }
        }
    }
}

/** "The video shows N reps, the set says M. Update the set?" */
@Composable
internal fun RepMismatchDialog(repMismatch: Pair<Int, Int>?, onAccept: () -> Unit, onDismiss: () -> Unit) {
    val (videoReps, setReps) = repMismatch ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SaiyanGray,
        title = { Text("Rep count", color = PowerAmber, fontWeight = FontWeight.Black) },
        text = {
            Text(
                "The video shows $videoReps ${if (videoReps == 1) "rep" else "reps"}, the set says $setReps. Update the set?",
                color = TextHigh
            )
        },
        confirmButton = { TextButton(onClick = onAccept) { Text("Update", color = NeonGreen, fontWeight = FontWeight.Black) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep $setReps", color = TextMuted) } }
    )
}

/** A Coach-tier coaching read-out for one rep (from the vbt-summary function, cached in Room). */
@Composable
private fun CoachSummaryCard(title: String, summary: String) {
    Column(
        Modifier.fillMaxWidth()
            .background(Armor, ArmorShapeSmall)
            .border(1.dp, PowerAmber.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(12.dp)
    ) {
        Text(title, color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(6.dp))
        Text(summary, color = TextHigh, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** Per-rep list + a velocity-drop chart for a multi-rep set — the set's velocity curve is the core
 * VBT signal (velocity falling across reps = fatigue). */
@Composable
private fun SetResultsSection(reps: List<RepResult>, selectedIndex: Int?, level: ConfidenceLevel, velocityLoss: Double?, onSelect: (Int) -> Unit) {
    val hidden = level == ConfidenceLevel.RED
    // The header adds its own " · est." on AMBER, so ask for the plain label.
    val lossText = speedLossLabel(velocityLoss, if (hidden) ConfidenceLevel.RED else ConfidenceLevel.GREEN)
    Text(
        "SET — ${reps.size} REPS" + (lossText?.let { " · $it" } ?: "") + if (level == ConfidenceLevel.AMBER) " · est." else "", color = NeonGreen, fontSize = 13.sp,
        fontWeight = FontWeight.Black
    )
    Spacer(Modifier.height(8.dp))
    if (hidden) {
        Text(REASON_PHONE_MOVED, color = DangerRed.copy(alpha = 0.85f), fontSize = 13.sp)
    } else {
        VelocityDropChart(
            reps.map { it.analysis.meanConcentricVelocityMs.toFloat() },
            modifier = Modifier.fillMaxWidth().height(120.dp)
        )
    }
    Spacer(Modifier.height(8.dp))
    reps.forEach { rep ->
        Row(
            Modifier.fillMaxWidth().clickable { onSelect(rep.index) }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rep ${rep.index}", color = if (rep.index == selectedIndex) PowerAmber else TextHigh, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(if (hidden) "—" else "${formatSpeed(rep.analysis.meanConcentricVelocityMs)} m/s", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Text(if (hidden) "—" else "pk %.2f".format(rep.analysis.peakVelocityMs), color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(0.9f))
            Text(if (hidden) "—" else "%.0f cm".format(rep.analysis.rangeOfMotionCm), color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(0.8f))
        }
    }
}

/** Mean concentric velocity per rep — bars + a connecting line so the drop across the set is obvious. */
@Composable
private fun VelocityDropChart(meanVels: List<Float>, modifier: Modifier = Modifier) {
    if (meanVels.isEmpty()) return
    val maxV = meanVels.max().coerceAtLeast(0.01f)
    Canvas(modifier) {
        val n = meanVels.size
        val gap = 6.dp.toPx()
        val barW = ((size.width - gap * (n + 1)) / n).coerceAtLeast(1f)
        val usableH = size.height * 0.9f
        fun barX(i: Int) = gap + i * (barW + gap)
        meanVels.forEachIndexed { i, v ->
            val h = (v / maxV) * usableH
            drawRect(color = NeonGreen.copy(alpha = 0.55f), topLeft = Offset(barX(i), size.height - h), size = Size(barW, h))
        }
        val path = Path()
        meanVels.forEachIndexed { i, v ->
            val cx = barX(i) + barW / 2f
            val cy = size.height - (v / maxV) * usableH
            if (i == 0) path.moveTo(cx, cy) else path.lineTo(cx, cy)
        }
        drawPath(path, PowerAmber, style = Stroke(width = 2.dp.toPx()))
    }
}

/**
 * The tracked marker path drawn over the calibration frame — the user's own at-a-glance check that
 * tracking actually followed the bar. A clean, roughly-vertical line means good tracking; a jagged
 * or teleporting line means the tracker latched onto the wrong thing and the numbers shouldn't be
 * trusted. Start = green, end = red.
 */
@Composable
private fun TrackedPathPreview(frame: Bitmap, samples: List<BarPathSample>, modifier: Modifier = Modifier) {
    var boxWidthPx by remember { mutableStateOf(1f) }
    var boxHeightPx by remember { mutableStateOf(1f) }

    Box(
        modifier
            .aspectRatio(frame.width.toFloat() / frame.height.toFloat())
            .onSizeChanged { size -> boxWidthPx = size.width.toFloat(); boxHeightPx = size.height.toFloat() }
    ) {
        Image(bitmap = frame.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val scaleX = boxWidthPx / frame.width
            val scaleY = boxHeightPx / frame.height
            val points = samples.map { Offset(it.xPx.toFloat() * scaleX, it.yPx.toFloat() * scaleY) }

            for (i in 0 until points.size - 1) {
                drawLine(
                    color = NeonGreen.copy(alpha = 0.75f),
                    start = points[i], end = points[i + 1],
                    strokeWidth = 4f
                )
            }
            points.firstOrNull()?.let { drawCircle(color = NeonGreen, radius = 8f, center = it) }
            points.lastOrNull()?.let { drawCircle(color = DangerRed, radius = 8f, center = it) }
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

/** "8" / "8.5" — RPE as logged elsewhere in the app. */
private fun formatRpe(rpe: Float): String = if (rpe % 1f == 0f) rpe.toInt().toString() else rpe.toString()
