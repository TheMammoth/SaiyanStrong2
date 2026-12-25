package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.TextHigh
import kotlinx.coroutines.launch

/** Width of the controls next to the video when the phone is on its side. */
private val SIDE_CONTROLS_WIDTH = 320.dp

/**
 * RESULTS, video first: the analysed video with the bar path takes all the space the controls leave; they
 * sit under it (next to it when the phone is on its side), never on it. Over the video, only at the top:
 * close, the set label, PR and the numbers box. DETAILS opens a sheet with the numbers, per-rep table and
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
    onPost: () -> Unit,
    onShareCard: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDuo: () -> Unit,
    onDismissAlert: () -> Unit,
    onTogglePathColor: () -> Unit,
    onReport: (includeClip: Boolean) -> Unit,
    onFixPlateSize: () -> Unit,
    /** The "Save video" page, shown instead of the result while it's open. */
    postPage: (@Composable () -> Unit)?,
    /** Null = a set of the workout or a saved analysis. With it, [onClose] goes one step back. */
    onNewVideo: (() -> Unit)?,
    /** Opens the exercise list. */
    onChangeLift: () -> Unit,
    onDismissLiftNotice: () -> Unit,
    details: @Composable (onPlayRep: (LongRange) -> Unit) -> Unit,
) {
    val reps = remember(uiState.repResults) { uiState.repResults.mapNotNull { it.analysis.metrics } }
    var showReadout by rememberSaveable { mutableStateOf(true) }
    if (postPage != null) {
        postPage()
        return
    }
    val painter = rememberOverlayPainter(uiState, reps, showNumbers = showReadout, showLabel = true)
    var showDetails by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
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

    val video: @Composable (Modifier) -> Unit = { modifier ->
        if (onNewVideo != null) Column(modifier) {
            // Above the video, or it would cover the numbers on it.
            Row(
                Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextHigh) }
                SmallButton(
                    uiState.liftName ?: "…", onChangeLift, Modifier.weight(1f), enabled = !isSaving && !uiState.isChangingLift, seed = "exercise"
                )
                NewVideoButton(onNewVideo, enabled = !isSaving && !uiState.isChangingLift)
            }
            ResultVideoSurface(playback, painter, hasCloseButton = true, modifier = Modifier.fillMaxWidth().weight(1f))
        } else Box(modifier) {
            ResultVideoSurface(playback, painter, hasCloseButton = true, modifier = Modifier.fillMaxSize())
            IconButton(onClick = onClose, modifier = Modifier.padding(4.dp).background(MatteBlack.copy(alpha = 0.6f), CircleShape)) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextHigh)
            }
        }
    }
    val controls: @Composable () -> Unit = {
        if (uiState.isChangingLift) LiftNoticeLine("Working…", onDismiss = null)
        else uiState.liftNotice?.let { LiftNoticeLine(it, onDismissLiftNotice) }
        if (uiState.velocityLossAlert) SpeedLossLine(uiState.velocityLoss ?: 0.0, onDismissAlert)
        uiState.romWarning?.takeIf { !uiState.isChangingLift }?.let { RomWarningLine(it, onFixPlateSize) }
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PlaybackRow(playback, reps, frameMs)
            ResultActionRow(
                canPost = canShare, canSave = canSave, isSaving = isSaving, isBusy = uiState.isChangingLift,
                onDetails = { showDetails = true }, onPost = onPost, onSave = onSave,
                onCompare = onDuo, onMore = { showMore = true }
            )
        }
    }

    // The status and navigation bars are already left free by the app's Scaffold.
    BoxWithConstraints(
        Modifier.fillMaxSize().background(MatteBlack)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                video(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(SIDE_CONTROLS_WIDTH).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) { controls() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                video(Modifier.weight(1f).fillMaxWidth())
                controls()
            }
        }
    }

    if (showMore) {
        ResultMoreSheet(
            canShareCard = canShare,
            canTrim = canTrim,
            showNumbers = showReadout,
            colorBySpeed = uiState.pathColorBySpeed,
            canReport = !uiState.isBuildingReport,
            onRepCard = onShareCard,
            onTrim = onTrim,
            canFixPlate = uiState.isReopened || !uiState.isSaved,
            onFixPlateSize = onFixPlateSize,
            canChangeLift = !uiState.isInRunningWorkout && (uiState.isReopened || !uiState.isSaved),
            isInRunningWorkout = uiState.isInRunningWorkout,
            onChangeLift = onChangeLift,
            onToggleNumbers = { showReadout = !showReadout },
            onTogglePathColor = onTogglePathColor,
            onReport = { showReport = true },
            onDelete = { confirmDelete = true },
            onDismiss = { showMore = false }
        )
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
                    color = TextHigh, fontSize = 13.sp
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp).clickable { includeClip = !includeClip },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Checkbox(checked = includeClip, onCheckedChange = { includeClip = it })
                    Text("Include the trimmed video clip", color = TextHigh, fontSize = 13.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSend(includeClip) }) { Text("Send", color = NeonGreen, fontWeight = FontWeight.Black) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextHigh) } }
    )
}
