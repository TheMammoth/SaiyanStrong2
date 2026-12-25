package com.saiyanstrong.presentation.screens.barpath

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.saiyanstrong.domain.util.CameraInUse
import com.saiyanstrong.domain.util.CameraStability
import com.saiyanstrong.domain.util.GravityTimeline
import com.saiyanstrong.domain.util.GyroTimeline
import com.saiyanstrong.domain.util.PhoneTilt
import com.saiyanstrong.domain.util.StabilityLevel
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.barpath.BarPathVideoRecorder
import com.saiyanstrong.util.barpath.CameraProblem
import com.saiyanstrong.util.barpath.StabilityMonitor
import com.saiyanstrong.util.rest.RestAlert

/** How to film, in one line (camera screen, and the confirm screen of an imported video). */
internal const val FILMING_LINE = "Side on to the bar end · 2–3 m away · whole plate in view, nothing in front of it · no bright window behind"

@Composable
internal fun RecordingStep(
    isStandalone: Boolean,
    film: FilmState,
    /** The set of the running workout that is filmed. */
    workoutSet: WorkoutSetUi?,
    tipsDismissed: Boolean,
    onDismissTips: () -> Unit,
    onFinished: (String?, GyroTimeline?, GravityTimeline?, CameraInUse?, Long, String?) -> Unit,
    onGalleryVideoPicked: (Uri) -> Unit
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

    KeepScreenOn()
    val isRecording = film.phase != FilmPhase.READY
    LockRotation(isRecording)
    DisposableEffect(isRecording) {
        RestAlert.isCameraRecording = isRecording
        onDispose { RestAlert.isCameraRecording = false }
    }
    /** Null until the first frame is on the screen. RECORD waits for it: a camera without a picture records nothing. */
    var cameraInUse by remember { mutableStateOf<CameraInUse?>(null) }
    /** Why there is no picture; null = nothing wrong (yet). */
    var cameraProblem by remember { mutableStateOf<CameraProblem?>(null) }
    var showCamera by remember { mutableStateOf(!isStandalone) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onGalleryVideoPicked) }

    val pickVideo = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }

    RecordingLayout(
        info = {
            if (workoutSet != null) Text(
                workoutSet.load, style = SaiyanType.Title, color = LocalManga.current.ink, modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                FILMING_LINE,
                color = TextMuted, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            if (!tipsDismissed) {
                BarPathTipsCard(onDismiss = onDismissTips, modifier = Modifier.padding(bottom = 12.dp))
            }
            if (isStandalone) {
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { cameraProblem = null; showCamera = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (showCamera) NeonGreen else TextMuted)
                    ) { Text("Record", fontSize = 13.sp, fontWeight = FontWeight.Black) }
                    OutlinedButton(
                        onClick = {
                            showCamera = false
                            pickVideo()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !isRecording, // it closes the camera
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (!showCamera) NeonGreen else TextMuted)
                    ) { Text("Import from gallery", fontSize = 13.sp, fontWeight = FontWeight.Black) }
                }
            }
        },
        picture = if (!showCamera) null else { modifier ->
            val problem = cameraProblem
            when {
                !hasPermission -> Box(modifier.background(SaiyanGray), contentAlignment = Alignment.Center) {
                    Text("Camera permission required", color = TextMuted, fontSize = 13.sp)
                }
                problem != null -> NoPicture(
                    problem, onStartAgain = { cameraProblem = null },
                    // Without STOP nobody knows when a set that isn't ticked was lifted.
                    onImport = pickVideo.takeIf { workoutSet?.isTicked != false }, modifier
                )
                else -> Box(modifier) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).also { previewView ->
                                // The whole recorded picture, nothing cut off.
                                previewView.scaleType = PreviewView.ScaleType.FIT_CENTER
                                cameraInUse = null
                                recorder.bindCamera(
                                    ctx, lifecycleOwner, previewView,
                                    onReady = { cameraInUse = it },
                                    onFailed = { cameraProblem = it }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        onRelease = recorder::release
                    )
                    FilmingHints(Modifier.align(Alignment.TopStart).padding(8.dp))
                }
            }
        },
        controls = {
            Text(
                // A blank line keeps the place, so the picture doesn't jump when the camera starts.
                cameraInUse?.line() ?: " ",
                style = SaiyanType.Small, textAlign = TextAlign.Center,
                color = if (cameraInUse?.isMainLens == false) LocalManga.current.redText else LocalManga.current.muted,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            OutlinedButton(
                onClick = {
                    if (!isRecording) {
                        film.start(System.currentTimeMillis())
                        recorder.startRecording(context) { path, timeline, camera, startUptime, errorDetail ->
                            onFinished(path, timeline, recorder.gravity, camera, startUptime, errorDetail)
                            film.phase = FilmPhase.READY
                        }
                    } else if (film.stop(System.currentTimeMillis())) {
                        recorder.stopRecording()
                    }
                },
                enabled = hasPermission && (isRecording || cameraInUse != null),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isRecording) DangerRed else NeonGreen)
            ) {
                Text(
                    if (isRecording) "STOP" else if (cameraInUse != null || cameraProblem != null) "RECORD" else "STARTING CAMERA…",
                    fontWeight = FontWeight.Black
                )
            }
        }
    )
}

/** In the picture's place when the camera doesn't work. The small line is for a screenshot: often the only log there is. */
@Composable
private fun NoPicture(problem: CameraProblem, onStartAgain: () -> Unit, onImport: (() -> Unit)?, modifier: Modifier) {
    val colors = LocalManga.current
    Column(
        modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Text(
            if (problem.isTurnedOff) "The camera is turned off on your phone. Look for 'Sensors off' or 'Camera access' in the quick settings."
            else "The camera gives no picture.",
            style = SaiyanType.Heading, color = colors.ink, textAlign = TextAlign.Center
        )
        Text(problem.details, style = SaiyanType.Small, color = colors.muted, textAlign = TextAlign.Center)
        MangaButton("Start again", onStartAgain, Modifier.fillMaxWidth())
        if (onImport != null) SecondaryButton("Import from gallery", onImport, Modifier.fillMaxWidth())
    }
}

/**
 * Keeps [controls] (RECORD) on the screen whatever the phone, the text size or the tips: [info] scrolls when it's long and
 * the [picture] gets the space that is left. Side by side when the phone lies on its side. No picture = only [info].
 */
@Composable
private fun RecordingLayout(info: @Composable () -> Unit, picture: (@Composable (Modifier) -> Unit)?, controls: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        val infoMaxHeight = maxHeight * 0.4f
        when {
            picture == null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { info() }
            maxWidth > maxHeight -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                picture(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(240.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { info() }
                    controls()
                }
            }
            else -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.heightIn(max = infoMaxHeight).verticalScroll(rememberScrollState())) { info() }
                picture(Modifier.fillMaxWidth().weight(1f))
                controls()
            }
        }
    }
}

/** Live "hold still" and "level" hints. They never block RECORD; a phone without the sensor shows no hint. */
@Composable
private fun FilmingHints(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var turnSpeed by remember { mutableStateOf<Float?>(null) }
    var tilt by remember { mutableStateOf<PhoneTilt?>(null) }
    DisposableEffect(context) {
        val monitor = StabilityMonitor(
            // Smoothed, or the hint would flicker between two readings.
            onMagnitudeChanged = { turnSpeed = turnSpeed?.let { old -> 0.8f * old + 0.2f * it } ?: it },
            onTiltChanged = { tilt = it }
        )
        monitor.start(context)
        onDispose { monitor.stop() }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        turnSpeed?.let {
            val steady = CameraStability.classify(it) == StabilityLevel.STABLE
            FilmingHint(if (steady) "Phone steady" else "Hold the phone still", steady)
        }
        tilt?.corrections()?.let { corrections ->
            if (corrections.isEmpty()) FilmingHint("Phone level", isGood = true)
            corrections.forEach { FilmingHint(it, isGood = false) }
        }
    }
}

@Composable
private fun FilmingHint(text: String, isGood: Boolean) {
    Text(
        text, color = if (isGood) TextHigh else DangerRed, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.background(MatteBlack.copy(alpha = 0.75f), ChipShape).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun BarPathTipsCard(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    ArmorCard("filming tips", modifier = modifier.fillMaxWidth()) {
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
