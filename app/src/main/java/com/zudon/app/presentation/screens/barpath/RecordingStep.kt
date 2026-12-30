package com.zudon.app.presentation.screens.barpath

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.util.CameraInUse
import com.zudon.app.domain.util.CameraStability
import com.zudon.app.domain.util.GravityTimeline
import com.zudon.app.domain.util.GyroTimeline
import com.zudon.app.domain.util.PhoneTilt
import com.zudon.app.domain.util.StabilityLevel
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.barpath.BarPathVideoRecorder
import com.zudon.app.util.barpath.CameraProblem
import com.zudon.app.util.barpath.StabilityMonitor
import com.zudon.app.util.rest.RestAlert

/** The camera angle, in both lists of filming tips. */
internal const val SIDE_TIP = "Exactly from the side is best, up to 30° is fine. From the front or the back doesn't work."

/** How to film, in one line (camera screen, and the confirm screen of an imported video). */
internal const val FILMING_LINE = "Side on to the bar end · 2–3 m away · whole plate in view, nothing in front of it · no bright window behind"

private const val DIP_LINE = "From the side · 3 m away · phone still, at the height of your belt · wrist, shoulder and belt in view the whole time"
private const val PULL_UP_LINE =
    "From straight behind · 3 m away · phone still, at the height of your back · both hands and your belt in view the whole time"
internal const val BELT_TIP = "Wear a belt, or tuck your shirt in: loose cloth moves on its own."

internal fun filmingLine(kind: FilmKind): String = when (kind) {
    FilmKind.PLATE -> FILMING_LINE
    FilmKind.DIP -> DIP_LINE
    FilmKind.PULL_UP -> PULL_UP_LINE
}

/** The card "Before you film". */
internal fun filmingTips(kind: FilmKind): List<String> = when (kind) {
    FilmKind.PLATE -> listOf(
        SIDE_TIP,
        "Keep the phone still and level with the bar: a tripod, or leaned against something.",
        "Keep one whole plate in view for the full lift. It sets the scale.",
        "Use good light, and keep people and racks out of the way of the plate."
    )
    FilmKind.DIP, FilmKind.PULL_UP -> listOf(filmingLine(kind), BELT_TIP, "Trim off climbing up and down.")
}

@Composable
internal fun RecordingStep(
    kind: FilmKind,
    isStandalone: Boolean,
    film: FilmState,
    /** The set of the running workout that is filmed. */
    workoutSet: WorkoutSetUi?,
    /** Space on the phone. */
    freeBytes: () -> Long,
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

    /** The camera was closed to pick a video. Nothing picked = it comes back. */
    var reopensCamera by remember { mutableStateOf(false) }
    val videoImport = rememberVideoImport { uri ->
        if (uri != null) onGalleryVideoPicked(uri) else if (reopensCamera) showCamera = true
        reopensCamera = false
    }
    val closeCamera = {
        reopensCamera = reopensCamera || showCamera
        showCamera = false
    }

    val colors = LocalManga.current
    VideoStepLayout(
        top = {
            if (workoutSet != null) Text(workoutSet.load, style = ZudonType.Title, color = colors.ink)
            // Asked again after every recording.
            val space = remember(film.phase == FilmPhase.READY) { littleSpaceText(freeBytes()) }
            space?.let { Text("! $it", style = ZudonType.Body, color = colors.redText) }
            Text(filmingLine(kind), style = ZudonType.Body, color = colors.muted)
            if (!tipsDismissed) BarPathTipsCard(kind, onDismiss = onDismissTips)
            if (isStandalone) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("Record", { cameraProblem = null; showCamera = true }, Modifier.weight(1f).fillMaxHeight(), solid = showCamera)
                    SmallButton(
                        "Import from gallery", { closeCamera(); videoImport.fromGallery() }, Modifier.weight(1f).fillMaxHeight(),
                        enabled = !isRecording, // it closes the camera
                        solid = !showCamera
                    )
                }
                BrowseFilesLink({ closeCamera(); videoImport.fromFiles() }, enabled = !isRecording)
            }
        },
        picture = if (!showCamera) null else { modifier ->
            val problem = cameraProblem
            when {
                !hasPermission -> Box(modifier.pictureFrame().background(colors.panel), contentAlignment = Alignment.Center) {
                    Text("Camera permission required", style = ZudonType.Body, color = colors.ink, textAlign = TextAlign.Center)
                }
                problem != null -> NoPicture(
                    problem, onStartAgain = { cameraProblem = null },
                    // Without STOP nobody knows when a set that isn't ticked was lifted.
                    videoImport.takeIf { workoutSet?.isTicked != false }, modifier
                )
                else -> Box(modifier.pictureFrame()) {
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
        main = {
            Text(
                // A blank line keeps the place, so the picture doesn't jump when the camera starts.
                cameraInUse?.line() ?: " ",
                style = ZudonType.Small, textAlign = TextAlign.Center,
                color = if (cameraInUse?.isMainLens == false) colors.redText else colors.muted,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
            MangaButton(
                if (isRecording) "Stop" else if (cameraInUse != null || cameraProblem != null) "Record" else "Starting camera…",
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
                modifier = Modifier.fillMaxWidth(),
                enabled = hasPermission && (isRecording || cameraInUse != null),
                seed = "film"
            )
        }
    )
}

/** In the picture's place when the camera doesn't work. The small line is for a screenshot: often the only log there is. */
@Composable
private fun NoPicture(problem: CameraProblem, onStartAgain: () -> Unit, videoImport: VideoImport?, modifier: Modifier) {
    val colors = LocalManga.current
    Column(
        modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Text(
            if (problem.isTurnedOff) "The camera is turned off on your phone. Look for 'Sensors off' or 'Camera access' in the quick settings."
            else "The camera gives no picture.",
            style = ZudonType.Heading, color = colors.ink, textAlign = TextAlign.Center
        )
        Text(problem.details, style = ZudonType.Small, color = colors.muted, textAlign = TextAlign.Center)
        MangaButton("Start again", onStartAgain, Modifier.fillMaxWidth())
        if (videoImport != null) {
            SecondaryButton("Import from gallery", videoImport.fromGallery, Modifier.fillMaxWidth())
            BrowseFilesLink(videoImport.fromFiles)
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

/** The sign says it too, not only the colour. */
@Composable
private fun FilmingHint(text: String, isGood: Boolean) {
    val colors = LocalManga.current
    Text(
        if (isGood) "✓ $text" else "! $text", style = ZudonType.Small, color = if (isGood) colors.ink else colors.redText,
        modifier = Modifier.background(colors.paper).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun BarPathTipsCard(kind: FilmKind, onDismiss: () -> Unit) {
    val colors = LocalManga.current
    MangaPanel("filming tips") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Before you film", style = ZudonType.Title, color = colors.ink, modifier = Modifier.weight(1f))
            SmallButton("Got it", onDismiss)
        }
        filmingTips(kind).forEach { tip ->
            Row(Modifier.padding(top = 8.dp)) {
                Box(Modifier.padding(top = 7.dp).size(7.dp).background(colors.ink))
                Spacer(Modifier.width(10.dp))
                Text(tip, style = ZudonType.Body, color = colors.ink)
            }
        }
    }
}
