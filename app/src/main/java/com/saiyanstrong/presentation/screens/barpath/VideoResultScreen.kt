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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.PrBadge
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
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDuo: () -> Unit,
    onDismissAlert: () -> Unit,
    onTogglePathColor: () -> Unit,
    onReport: (includeClip: Boolean) -> Unit,
    onFixPlateSize: () -> Unit,
    details: @Composable (onPlayRep: (LongRange) -> Unit) -> Unit,
) {
    val level = uiState.confidence?.level ?: ConfidenceLevel.GREEN
    val reps = remember(uiState.repResults) { uiState.repResults.mapNotNull { it.analysis.metrics } }
    val numbersOnLeft = remember(uiState.trackedSamples, reps, uiState.videoWidthPx) {
        readoutOnLeft(uiState.trackedSamples, reps, uiState.videoWidthPx)
    }
    var showReadout by rememberSaveable { mutableStateOf(true) }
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
        Box(modifier) {
            ResultVideoSurface(
                playback = playback,
                videoWidthPx = uiState.videoWidthPx,
                videoHeightPx = uiState.videoHeightPx,
                samples = uiState.trackedSamples,
                reps = reps,
                level = level,
                showReadout = showReadout,
                readoutOnLeft = numbersOnLeft,
                colorBySpeed = uiState.pathColorBySpeed,
                modifier = Modifier.fillMaxSize(),
                label = { ResultLabel(uiState.resultLabel, uiState.isPr) }
            )
            IconButton(onClick = onClose, modifier = Modifier.padding(4.dp).background(MatteBlack.copy(alpha = 0.6f), CircleShape)) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextHigh)
            }
        }
    }
    val controls: @Composable () -> Unit = {
        if (uiState.velocityLossAlert) SpeedLossLine(uiState.velocityLoss ?: 0.0, onDismissAlert)
        uiState.romWarning?.let { RomWarningLine(it, onFixPlateSize) }
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PlaybackRow(playback, reps, frameMs)
            ResultActionRow(
                canPost = canShare, canSave = canSave, isSaving = isSaving,
                onDetails = { showDetails = true }, onPost = onShare, onSave = onSave,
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
            onRepCard = onShare,
            onTrim = onTrim,
            canFixPlate = uiState.isReopened || !uiState.isSaved,
            onFixPlateSize = onFixPlateSize,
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

/** Over the top of the video: the set label on one line (in full in Details) and PR. */
@Composable
private fun ResultLabel(label: String?, isPr: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        label?.let {
            Text(
                it, color = TextHigh, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).background(MatteBlack.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        if (isPr) PrBadge()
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
