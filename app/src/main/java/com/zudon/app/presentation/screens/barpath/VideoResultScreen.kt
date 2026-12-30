package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.presentation.components.MangaIconButton
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.theme.LocalManga
import kotlinx.coroutines.launch

/** Width of the controls next to the video when the phone is on its side. */
private val SIDE_CONTROLS_WIDTH = 320.dp

/**
 * RESULTS, video first: the analysed video with the bar path takes all the space the controls leave; they
 * sit under it (next to it when the phone is on its side), never on it. Over the video, only at the top:
 * close, the set label, PR and the numbers box. Details opens a sheet with [details], which gets a
 * "play this rep" callback.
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
    /** Pull-ups, chin-ups and dips: the hand and the shoulder are tapped again. */
    onTapAgain: () -> Unit,
    /** The "Save video" page, shown instead of the result while it's open. */
    postPage: (@Composable () -> Unit)?,
    /** Null = a set of the workout or a saved analysis. With it, [onClose] goes one step back. */
    onNewVideo: (() -> Unit)?,
    /** Opens the exercise list. */
    onChangeLift: () -> Unit,
    /** A video that was kept for later: it stays when the analysis is discarded. */
    keepsVideo: Boolean,
    onDismissLiftNotice: () -> Unit,
    /** The numbers on the video were dragged; null = back to the automatic place. */
    onMoveNumbers: (NumbersPlace?) -> Unit,
    showsMoveHint: Boolean,
    onMoveHintSeen: () -> Unit,
    details: @Composable (onPlayRep: (LongRange) -> Unit) -> Unit,
) {
    val reps = remember(uiState.repResults) { uiState.repResults.mapNotNull { it.analysis.metrics } }
    val isArmRuler = uiState.confidence?.armIsRuler == true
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

    val colors = LocalManga.current
    val surface: @Composable (hasCloseButton: Boolean, Modifier) -> Unit = { hasCloseButton, modifier ->
        ResultVideoSurface(playback, painter, hasCloseButton, modifier, onMoveNumbers, showsMoveHint, onMoveHintSeen)
    }
    val video: @Composable (Modifier) -> Unit = { modifier ->
        if (onNewVideo != null) Column(modifier) {
            // Above the video, or it would cover the numbers on it.
            Row(
                Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.ink) }
                SmallButton(
                    uiState.liftName ?: "…", onChangeLift, Modifier.weight(1f), enabled = !isSaving && !uiState.isChangingLift, seed = "exercise"
                )
                NewVideoButton(onNewVideo, enabled = !isSaving && !uiState.isChangingLift)
            }
            surface(true, Modifier.fillMaxWidth().weight(1f))
        } else if (hasNumbersStrip(uiState.videoWidthPx, uiState.videoHeightPx)) Column(modifier) {
            // Above the video too: the strip goes over the full width.
            MangaIconButton(Icons.Filled.Close, "Close", onClose, Modifier.padding(4.dp))
            surface(false, Modifier.fillMaxWidth().weight(1f))
        } else Box(modifier) {
            surface(true, Modifier.fillMaxSize())
            MangaIconButton(Icons.Filled.Close, "Close", onClose, Modifier.padding(4.dp))
        }
    }
    val controls: @Composable (noticesMaxHeight: Dp) -> Unit = { noticesMaxHeight ->
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // They scroll when they get too high, so the video never disappears.
            Column(
                Modifier.fillMaxWidth().heightIn(max = noticesMaxHeight).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (uiState.isChangingLift) LiftNoticeLine("Working…", onDismiss = null)
                else uiState.liftNotice?.let { LiftNoticeLine(it, onDismissLiftNotice) }
                if (uiState.velocityLossAlert) SpeedLossLine(uiState.velocityLoss ?: 0.0, onDismissAlert)
                uiState.romWarning?.takeIf { !uiState.isChangingLift }?.let {
                    if (isArmRuler) BodyRomWarningLine(
                        it, uiState.filmKind ?: FilmKind.PULL_UP, onTapAgain.takeIf { !uiState.isReopened && !isSaving }
                    ) else RomWarningLine(it, onFixPlateSize)
                }
            }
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
        Modifier.fillMaxSize().background(colors.paper)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        val noticesMaxHeight = maxHeight / 3
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                video(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(SIDE_CONTROLS_WIDTH).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) { controls(noticesMaxHeight) }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                video(Modifier.weight(1f).fillMaxWidth())
                controls(noticesMaxHeight)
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
            onFixPlateSize = onFixPlateSize.takeIf { !isArmRuler },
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
        MangaSheet("result details", onDismiss = { showDetails = false }, sheetState) {
            details { range ->
                scope.launch {
                    sheetState.hide()
                    showDetails = false
                    playback.playRange(range)
                }
            }
        }
    }
    if (confirmDelete) DeleteAnalysisDialog(isSaved = uiState.isReopened, keepsVideo = keepsVideo, onDelete = onDelete, onDismiss = { confirmDelete = false })
}
