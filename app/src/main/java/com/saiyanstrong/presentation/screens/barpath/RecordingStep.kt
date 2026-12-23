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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.saiyanstrong.domain.util.GyroTimeline
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.barpath.BarPathVideoRecorder

@Composable
internal fun RecordingStep(
    isStandalone: Boolean,
    tipsDismissed: Boolean,
    onDismissTips: () -> Unit,
    onFinished: (String?, GyroTimeline?, Double, Double, Long, String?) -> Unit,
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

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Point the camera from the side so one whole plate stays in frame for the full lift.",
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

            if (hasPermission) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { previewView ->
                            isCameraBound = false
                            recorder.bindCamera(
                                ctx, lifecycleOwner, previewView,
                                onError = { snackbarMessage = it }, onBound = { isCameraBound = true }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(360.dp)
                )
            } else {
                Box(
                    Modifier.fillMaxWidth().height(360.dp).background(SaiyanGray),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Camera permission required", color = TextMuted, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(16.dp))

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
