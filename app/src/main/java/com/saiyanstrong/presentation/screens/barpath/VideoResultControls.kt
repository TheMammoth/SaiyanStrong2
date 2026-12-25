package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.util.RomWarning
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** The words under the icons stop growing here, so five buttons fit in one row. */
private const val MAX_BUTTON_FONT_SCALE = 1.2f

/** Row 1 under the video: frame steps, play / pause, the scrub bar and the speed. */
@Composable
internal fun PlaybackRow(playback: ResultPlayback, reps: List<RepMetrics>, frameMs: Long, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FrameStepButton(Icons.Filled.SkipPrevious, "One frame back (hold to keep stepping)") { playback.step(-1, frameMs) }
        IconButton(onClick = playback::togglePlay) {
            Icon(
                if (playback.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playback.playing) "Pause" else "Play", tint = TextHigh
            )
        }
        FrameStepButton(Icons.Filled.SkipNext, "One frame forward (hold to keep stepping)") { playback.step(1, frameMs) }
        ScrubBar(playback, reps, Modifier.weight(1f).padding(horizontal = 8.dp))
        IconButton(
            onClick = playback::cycleSpeed,
            modifier = Modifier.semantics { contentDescription = "Playback speed ${speedLabel(playback.speed)}" }
        ) {
            Text(speedLabel(playback.speed), color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
        }
    }
}

/** The trimmed part of the video with the reps marked. Tap or drag pauses and goes to that frame. */
@Composable
private fun ScrubBar(playback: ResultPlayback, reps: List<RepMetrics>, modifier: Modifier = Modifier) {
    val range = playback.rangeMs
    val lengthMs = (range.last - range.first).coerceAtLeast(1L)
    val fraction = ((playback.positionMs - range.first).toFloat() / lengthMs).coerceIn(0f, 1f)
    val marks = repMarks(reps, range)
    val scrub by rememberUpdatedState { f: Float -> playback.scrubTo(range.first + (f.coerceIn(0f, 1f) * lengthMs).toLong()) }
    val colors = LocalManga.current
    Canvas(
        modifier.height(48.dp)
            .semantics {
                contentDescription = "Position in the video"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { scrub(it); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    scrub(down.position.x / size.width)
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        scrub(change.position.x / size.width)
                    }
                }
            }
    ) {
        val barHeight = 8.dp.toPx()
        val top = (size.height - barHeight) / 2f
        val corner = CornerRadius(barHeight / 2f)
        drawRoundRect(colors.muted.copy(alpha = 0.35f), Offset(0f, top), Size(size.width, barHeight), corner)
        marks.forEach { mark ->
            val left = mark.start * size.width
            val width = ((mark.endInclusive - mark.start) * size.width).coerceAtLeast(2.dp.toPx())
            drawRoundRect(colors.muted, Offset(left, top), Size(width, barHeight), corner)
        }
        val thumbWidth = 5.dp.toPx()
        val thumbHeight = 24.dp.toPx()
        drawRoundRect(
            colors.red, Offset(fraction * (size.width - thumbWidth), (size.height - thumbHeight) / 2f),
            Size(thumbWidth, thumbHeight), CornerRadius(thumbWidth / 2f)
        )
    }
}

/** Row 2 under the video. "Post" opens the "Save video" page. */
@Composable
internal fun ResultActionRow(
    canPost: Boolean,
    canSave: Boolean,
    isSaving: Boolean,
    /** The exercise is being changed: a moment without Post, Save, Compare and More. */
    isBusy: Boolean,
    onDetails: () -> Unit,
    onPost: () -> Unit,
    onSave: () -> Unit,
    onCompare: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_BUTTON_FONT_SCALE))) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ActionButton(Icons.Filled.BarChart, "Details", main = true, onClick = onDetails)
            ActionButton(Icons.Filled.Share, "Post", enabled = canPost && !isBusy, onClick = onPost)
            if (canSave) ActionButton(Icons.Filled.Save, if (isSaving) "Saving" else "Save", enabled = !isSaving && !isBusy, onClick = onSave)
            ActionButton(Icons.Filled.CompareArrows, "Compare", enabled = !isBusy, onClick = onCompare)
            ActionButton(Icons.Filled.MoreVert, "More", enabled = !isBusy, onClick = onMore)
        }
    }
}

@Composable
private fun RowScope.ActionButton(icon: ImageVector, label: String, enabled: Boolean = true, main: Boolean = false, onClick: () -> Unit) {
    val color = when {
        !enabled -> TextMuted
        main -> LocalManga.current.onRed
        else -> TextHigh
    }
    Column(
        Modifier.weight(1f).height(60.dp).clip(ButtonShape).background(if (main) GiOrange else ArmorRaised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

/** The speed-loss warning: a line between the video and the controls. */
@Composable
internal fun SpeedLossLine(lossFraction: Double, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(LocalManga.current.ink).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "! Speed loss %.0f%% — end the set?".format(lossFraction * 100),
            color = LocalManga.current.onInk, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDismiss) { Text("OK", color = LocalManga.current.onInk, fontWeight = FontWeight.Black) }
    }
}

/** What the change of the exercise did. Without [onDismiss] it's still going on. */
@Composable
internal fun LiftNoticeLine(text: String, onDismiss: (() -> Unit)?) {
    val colors = LocalManga.current
    Row(Modifier.fillMaxWidth().background(colors.panel).padding(start = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = SaiyanType.Body, color = colors.ink, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
        if (onDismiss != null) TextButton(onClick = onDismiss) { Text("OK", style = SaiyanType.Heading, color = colors.ink) }
    }
}

/** The ROM doesn't fit this lift: probably the wrong plate. */
@Composable
internal fun RomWarningLine(warning: RomWarning, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(ArmorRaised).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "%.0f cm is far from your usual %.0f cm. Is the line on the biggest plate?".format(warning.measuredCm, warning.usualCm),
            color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(vertical = 6.dp)
        )
        TextButton(onClick = onFix) { Text("Fix plate size", color = TextHigh, fontWeight = FontWeight.Black) }
    }
}

/** Everything that isn't needed all the time. The two switches keep the sheet open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResultMoreSheet(
    canShareCard: Boolean,
    canTrim: Boolean,
    showNumbers: Boolean,
    colorBySpeed: Boolean,
    canReport: Boolean,
    onRepCard: () -> Unit,
    onTrim: () -> Unit,
    canFixPlate: Boolean,
    onFixPlateSize: () -> Unit,
    canChangeLift: Boolean,
    isInRunningWorkout: Boolean,
    onChangeLift: () -> Unit,
    onToggleNumbers: () -> Unit,
    onTogglePathColor: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun closeThen(action: () -> Unit) {
        scope.launch {
            sheetState.hide()
            onDismiss()
            action()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MatteBlack) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            MoreItem(Icons.Filled.Image, "Rep card", enabled = canShareCard) { closeThen(onRepCard) }
            MoreItem(Icons.Filled.ContentCut, "Trim the video", enabled = canTrim) { closeThen(onTrim) }
            MoreItem(Icons.Filled.Adjust, "Fix plate size", enabled = canFixPlate) { closeThen(onFixPlateSize) }
            MoreItem(
                Icons.Filled.Edit, "Change exercise", enabled = canChangeLift, value = if (isInRunningWorkout) "After the workout" else null
            ) { closeThen(onChangeLift) }
            MoreItem(Icons.Filled.Straighten, "Numbers on the video", value = if (showNumbers) "On" else "Off", onClick = onToggleNumbers)
            MoreItem(Icons.Filled.Palette, "Path colour", value = if (colorBySpeed) "Speed" else "Single colour", onClick = onTogglePathColor)
            MoreItem(Icons.Filled.Flag, "Report a tracking problem", enabled = canReport) { closeThen(onReport) }
            MoreItem(Icons.Filled.Delete, "Delete this analysis", tint = DangerRed) { closeThen(onDelete) }
        }
    }
}

@Composable
private fun MoreItem(icon: ImageVector, label: String, enabled: Boolean = true, value: String? = null, tint: Color = TextHigh, onClick: () -> Unit) {
    val color = if (enabled) tint else TextMuted
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Spacer(Modifier.width(16.dp))
        Text(label, color = color, fontSize = 15.sp, modifier = Modifier.weight(1f))
        value?.let { Text(it, color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black) }
    }
}

/** "slow → fast" with the speed ramp and its end values (m/s). */
@Composable
internal fun SpeedLegend(peakMs: Double, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("slow ${formatSpeed(0.0)}", color = TextHigh, fontSize = 13.sp)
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
        Text("${formatSpeed(peakMs)} m/s fast", color = TextHigh, fontSize = 13.sp)
    }
}

internal fun speedLabel(speed: Float): String = when (speed) {
    0.25f -> "¼×"
    0.5f -> "½×"
    1.5f -> "1.5×"
    2f -> "2×"
    else -> "1×"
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
        Icon(icon, contentDescription = null, tint = TextHigh)
    }
}
