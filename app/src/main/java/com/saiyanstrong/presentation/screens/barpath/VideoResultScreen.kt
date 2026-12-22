package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.DangerRed

import androidx.compose.material3.TextButton

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.PrBadge
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * RESULTS, video first: the analysed video fills the screen with the bar path; bottom-left the set
 * label (+ PR); a right-hand action rail; DETAILS opens a sheet with the numbers, per-rep table and
 * charts. [details] renders the sheet's content — the existing results content — given the shared
 * playback and a "play this rep" callback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoResultScreen(
    playback: ResultPlayback,
    uiState: BarPathCaptureUiState,
    frameMs: Long,
    canTrim: Boolean,
    canShare: Boolean,
    canSave: Boolean,
    isSaving: Boolean,
    onClose: () -> Unit,
    onTrim: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDuo: () -> Unit,
    onDismissAlert: () -> Unit,
    onReport: (includeClip: Boolean) -> Unit,
    details: @Composable (onPlayRep: (LongRange) -> Unit) -> Unit,
) {
    val level = uiState.confidence?.level ?: ConfidenceLevel.GREEN
    val reps = uiState.repResults.mapNotNull { it.analysis.metrics }
    var showReadout by remember { mutableStateOf(true) }
    var showDetails by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    if (showReport) {
        ReportProblemDialog(
            onSend = { includeClip -> showReport = false; onReport(includeClip) },
            onDismiss = { showReport = false }
        )
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(MatteBlack)) {
        ResultVideoSurface(
            playback = playback,
            videoWidthPx = uiState.videoWidthPx,
            videoHeightPx = uiState.videoHeightPx,
            samples = uiState.trackedSamples,
            reps = reps,
            level = level,
            showReadout = showReadout,
            colorBySpeed = uiState.pathColorBySpeed,
            modifier = Modifier.fillMaxSize()
        )

        IconButton(onClick = onClose, modifier = Modifier.statusBarsPadding().padding(4.dp).align(Alignment.TopStart)) {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
        }

        // Right-hand action rail.
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 6.dp)
                .background(MatteBlack.copy(alpha = 0.55f), RoundedCornerShape(24.dp)).padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(onClick = playback::cycleSpeed, modifier = Modifier.semantics { contentDescription = "Playback speed ${speedLabel(playback.speed)}" }) {
                Text(speedLabel(playback.speed), color = NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
            FrameStepButton(Icons.Filled.SkipPrevious, "One frame back (hold to keep stepping)") { playback.step(-1, frameMs) }
            RailButton(
                if (playback.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (playback.playing) "Pause" else "Play", onClick = playback::togglePlay
            )
            FrameStepButton(Icons.Filled.SkipNext, "One frame forward (hold to keep stepping)") { playback.step(1, frameMs) }
            RailButton(Icons.Filled.ContentCut, "Trim the video", enabled = canTrim, onClick = onTrim)
            RailButton(Icons.Filled.CompareArrows, "Duo: compare with another rep or set", onClick = onDuo)
            RailButton(Icons.Filled.Share, "Share rep card", enabled = canShare, onClick = onShare)
            if (canSave) RailButton(Icons.Filled.Save, if (isSaving) "Saving" else "Save to set", enabled = !isSaving, tint = NeonGreen, onClick = onSave)
            RailButton(Icons.Filled.Delete, "Delete this analysis") { confirmDelete = true }
            RailButton(Icons.Filled.Flag, "Report a tracking problem", enabled = !uiState.isBuildingReport) { showReport = true }
            RailButton(
                Icons.Filled.Straighten, if (showReadout) "Hide measurements" else "Show measurements",
                tint = if (showReadout) NeonGreen else Color.White
            ) { showReadout = !showReadout }
        }

        // Bottom: set label + PR, then DETAILS.
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().navigationBarsPadding().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 64.dp)) {
                uiState.resultLabel?.let {
                    Text(
                        it, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.background(MatteBlack.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (uiState.isPr) {
                    Spacer(Modifier.width(6.dp))
                    PrBadge()
                }
            }
            if (uiState.velocityLossAlert) {
                Spacer(Modifier.size(6.dp))
                Row(
                    Modifier.fillMaxWidth().padding(end = 64.dp).background(DangerRed.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Speed loss %.0f%% — end the set?".format((uiState.velocityLoss ?: 0.0) * 100),
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissAlert) { Text("OK", color = Color.White, fontWeight = FontWeight.Black) }
                }
            }
            val lossLabel = speedLossLabel(uiState.velocityLoss, level)
            if (lossLabel != null || uiState.changeVsLastTime != null) {
                Spacer(Modifier.size(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(end = 64.dp)) {
                    listOfNotNull(lossLabel, uiState.changeVsLastTime?.takeIf { level != ConfidenceLevel.RED }).forEach { text ->
                        Text(
                            text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.background(MatteBlack.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            if (uiState.pathColorBySpeed && level != ConfidenceLevel.RED && reps.isNotEmpty()) {
                Spacer(Modifier.size(6.dp))
                SpeedLegendChip(reps.maxOf { it.peakVelocity.velocityMs })
            }
            Spacer(Modifier.size(8.dp))
            SaiyanButton(onClick = { showDetails = true }, modifier = Modifier.fillMaxWidth()) {
                Text("DETAILS", fontWeight = FontWeight.Black)
            }
        }
    }

    if (showDetails) {
        ModalBottomSheet(onDismissRequest = { showDetails = false }, sheetState = sheetState, containerColor = MatteBlack) {
            details { range ->
                scope.launch {
                    sheetState.hide()
                    showDetails = false
                    playback.playRange(range)
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "DELETE ANALYSIS",
            message = if (uiState.isReopened) "Delete this saved analysis and its video? This can't be undone."
            else "Discard this analysis?",
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false }
        )
    }
}

/** "slow → fast" with the speed ramp and its end values (m/s). */
@Composable
private fun SpeedLegendChip(peakMs: Double) {
    Row(
        Modifier.background(MatteBlack.copy(alpha = 0.6f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("slow ${formatSpeed(0.0)}", color = Color.White, fontSize = 11.sp)
        Spacer(Modifier.width(6.dp))
        Canvas(Modifier.width(72.dp).height(8.dp)) {
            val steps = 24
            val w = size.width / steps
            for (i in 0 until steps) {
                drawRect(
                    Color(speedColorArgb((i + 0.5) / steps * peakMs, peakMs)),
                    topLeft = Offset(i * w, 0f), size = Size(w + 1f, size.height)
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text("${formatSpeed(peakMs)} m/s fast", color = Color.White, fontSize = 11.sp)
    }
}

internal fun speedLabel(speed: Float): String = when (speed) {
    0.25f -> "¼×"
    0.5f -> "½×"
    1.5f -> "1.5×"
    2f -> "2×"
    else -> "1×"
}

@Composable
private fun RailButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = description, tint = if (enabled) tint else Color.White.copy(alpha = 0.3f))
    }
}

/** Tap = one frame; hold = keep stepping every 90 ms. */
@Composable
private fun FrameStepButton(icon: ImageVector, description: String, onStep: () -> Unit) {
    val scope = rememberCoroutineScope()
    Box(
        Modifier.size(48.dp)
            .semantics {
                contentDescription = description
                role = Role.Button
                onClick { onStep(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onStep()
                    val repeat = scope.launch {
                        delay(400)
                        while (isActive) {
                            onStep()
                            delay(90)
                        }
                    }
                    tryAwaitRelease()
                    repeat.cancel()
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White)
    }
}

/** "Report a tracking problem": the clip is off unless ticked; the zip opens in the share sheet. */
@Composable
private fun ReportProblemDialog(onSend: (includeClip: Boolean) -> Unit, onDismiss: () -> Unit) {
    var includeClip by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatteBlack,
        title = { Text("Report a tracking problem", color = NeonGreen, fontWeight = FontWeight.Black) },
        text = {
            Column {
                Text(
                    "Makes a zip with the tracked frames, the analysis settings and results, the app version, " +
                        "phone model and Android version. You choose where to send it.",
                    color = Color.White, fontSize = 13.sp
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp).clickable { includeClip = !includeClip },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Checkbox(checked = includeClip, onCheckedChange = { includeClip = it })
                    Text("Include the trimmed video clip", color = Color.White, fontSize = 13.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSend(includeClip) }) { Text("SEND", color = NeonGreen, fontWeight = FontWeight.Black) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = Color.White) } }
    )
}
