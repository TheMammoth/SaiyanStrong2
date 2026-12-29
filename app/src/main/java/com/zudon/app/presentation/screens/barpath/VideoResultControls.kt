package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.util.RomWarning
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.MangaIconButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** The words in the buttons under a video stop growing here. */
private const val MAX_BUTTON_FONT_SCALE = 1.2f

/** What "Compare" with its icon needs at normal text. Less than that = the buttons go in two rows. */
private val MIN_ACTION_WIDTH = 62.dp

@Composable
private fun ButtonTextSize(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_BUTTON_FONT_SCALE)), content = content
    )
}

/** Row 1 under the result video. */
@Composable
internal fun PlaybackRow(playback: ResultPlayback, reps: List<RepMetrics>, frameMs: Long, modifier: Modifier = Modifier) = PlaybackRow(
    playing = playback.playing, speed = playback.speed, onTogglePlay = playback::togglePlay, onCycleSpeed = playback::cycleSpeed,
    fraction = { playback.rangeMs.let { (playback.positionMs - it.first).toFloat() / it.lengthMs() } },
    onScrub = { to -> playback.rangeMs.let { playback.scrubTo(it.first + (to * it.lengthMs()).toLong()) } },
    modifier = modifier, marks = { repMarks(reps, playback.rangeMs) }, onStep = { playback.step(it, frameMs) }
)

private fun LongRange.lengthMs(): Long = (last - first).coerceAtLeast(1L)

/**
 * Frame steps (only with [onStep]), play / pause, the scrub bar and the speed. [fraction] and [marks] are read while
 * drawing, so a playing video only draws the scrub bar again.
 */
@Composable
internal fun PlaybackRow(
    playing: Boolean,
    onTogglePlay: () -> Unit,
    fraction: () -> Float,
    onScrub: (Float) -> Unit,
    modifier: Modifier = Modifier,
    speed: Float = 1f,
    /** Null = no speed button. */
    onCycleSpeed: (() -> Unit)? = null,
    marks: () -> List<ClosedFloatingPointRange<Float>> = { emptyList() },
    onStep: ((frames: Int) -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onStep != null) FrameStepButton(Icons.Filled.SkipPrevious, "One frame back (hold to keep stepping)") { onStep(-1) }
        MangaIconButton(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", onTogglePlay, seed = "play")
        if (onStep != null) FrameStepButton(Icons.Filled.SkipNext, "One frame forward (hold to keep stepping)") { onStep(1) }
        ScrubLine(fraction, onScrub, Modifier.weight(1f).padding(horizontal = 4.dp), marks)
        if (onCycleSpeed != null) ButtonTextSize {
            val colors = LocalManga.current
            Box(
                Modifier.size(48.dp).cutBox("speed", colors.panel, colors.ink, ink = BoxInk.CLEAN)
                    .clickable(role = Role.Button, onClick = onCycleSpeed)
                    .semantics { contentDescription = "Playback speed ${speedLabel(speed)}" },
                contentAlignment = Alignment.Center
            ) { Text(speedLabel(speed), style = ZudonType.Small.copy(fontWeight = FontWeight.Bold), color = colors.ink, maxLines = 1, softWrap = false) }
        }
    }
}

private class ResultAction(val icon: ImageVector, val label: String, val enabled: Boolean, val onClick: () -> Unit, val seed: String = label)

/** Under the scrub bar, the first one red. In two rows when "Compare" would be cut off. "Post" opens the "Save video" page. */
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
) = ButtonTextSize {
    val actions = listOfNotNull(
        ResultAction(Icons.Filled.BarChart, "Details", true, onDetails),
        ResultAction(Icons.Filled.Share, "Post", canPost && !isBusy, onPost),
        if (canSave) ResultAction(Icons.Filled.Save, if (isSaving) "Saving" else "Save", !isSaving && !isBusy, onSave, seed = "Save") else null,
        ResultAction(Icons.Filled.CompareArrows, "Compare", !isBusy, onCompare),
        ResultAction(Icons.Filled.MoreVert, "More", !isBusy, onMore),
    )
    val gap = 4.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthEach = (maxWidth - gap * (actions.size - 1)) / actions.size
        val perRow = if (widthEach >= MIN_ACTION_WIDTH * LocalDensity.current.fontScale) actions.size else (actions.size + 1) / 2
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            actions.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { ActionButton(it, isMain = it === actions.first()) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.ActionButton(action: ResultAction, isMain: Boolean) {
    val colors = LocalManga.current
    val color = if (!action.enabled) colors.muted else if (isMain) colors.onRed else colors.ink
    Column(
        Modifier.weight(1f).height(60.dp)
            .cutBox(action.seed, if (isMain) colors.red else colors.panel, if (action.enabled) colors.ink else colors.muted, 2.dp, ink = BoxInk.CLEAN)
            .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(action.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(action.label, style = ZudonType.Small.copy(fontWeight = FontWeight.Bold), color = color, maxLines = 1, softWrap = false)
    }
}

/** The speed-loss warning. */
@Composable
internal fun SpeedLossLine(lossFraction: Double, onDismiss: () -> Unit) =
    WarningBox("Speed loss %.0f%%, end the set?".format(lossFraction * 100), "speed loss", action = "OK", onAction = onDismiss)

/** What the change of the exercise did. Without [onDismiss] it's still going on. */
@Composable
internal fun LiftNoticeLine(text: String, onDismiss: (() -> Unit)?) =
    NoticeBox(text, "exercise notice", action = if (onDismiss != null) "OK" else null, onAction = onDismiss ?: {})

/** The ROM doesn't fit this lift: probably the wrong plate. */
@Composable
internal fun RomWarningLine(warning: RomWarning, onFix: () -> Unit) = WarningBox(
    "${warning.text()} Is the line on the biggest plate?", "range of motion", action = "Fix plate size", onAction = onFix
)

/** The same for a lift with the arm as its ruler. [onTapAgain] null = a saved result, its taps are gone. */
@Composable
internal fun BodyRomWarningLine(warning: RomWarning, kind: FilmKind, onTapAgain: (() -> Unit)?) = WarningBox(
    "${warning.text()} ${BodyWords.wereTapsRight(kind)}", "range of motion",
    action = if (onTapAgain != null) "Tap again" else null, onAction = { onTapAgain?.invoke() }
)

private fun RomWarning.text(): String = "%.0f cm is far from your usual %.0f cm.".format(measuredCm, usualCm)

/** "slow → fast" with the speed ramp and its end values (m/s). */
@Composable
internal fun SpeedLegend(peakMs: Double, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("slow ${formatSpeed(0.0)}", style = ZudonType.Small, color = colors.ink)
        Canvas(Modifier.width(72.dp).height(10.dp)) {
            val steps = 24
            val w = size.width / steps
            for (i in 0 until steps) {
                drawRect(
                    Color(speedColorArgb((i + 0.5) / steps * peakMs, peakMs)),
                    topLeft = Offset(i * w, 0f), size = Size(w + 1f, size.height)
                )
            }
        }
        Text("${formatSpeed(peakMs)} m/s fast", style = ZudonType.Small, color = colors.ink)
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
    val colors = LocalManga.current
    val scope = rememberCoroutineScope()
    val step by rememberUpdatedState(onStep)
    Box(
        Modifier.size(48.dp)
            .cutBox(description, colors.panel, colors.ink, ink = BoxInk.CLEAN)
            .semantics {
                contentDescription = description
                role = Role.Button
                onClick { step(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    step()
                    val repeat = scope.launch {
                        delay(400)
                        while (isActive) {
                            step()
                            delay(90)
                        }
                    }
                    tryAwaitRelease()
                    repeat.cancel()
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.ink)
    }
}

@Preview(name = "Controls", widthDp = 411)
@Preview(name = "Small phone, or on its side", widthDp = 320)
@Preview(name = "Big text", widthDp = 360, fontScale = 1.5f)
@Composable
private fun ResultControlsPreview() = AlwaysNight {
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LiftNoticeLine("Changed to Bench Press (Barbell)", onDismiss = {})
        SpeedLossLine(0.24, onDismiss = {})
        RomWarningLine(RomWarning(measuredCm = 90.0, usualCm = 58.0), onFix = {})
        PlaybackRow(
            playing = false, onTogglePlay = {}, fraction = { 0.4f }, onScrub = {}, speed = 1.5f, onCycleSpeed = {},
            marks = { listOf(0.1f..0.3f, 0.5f..0.75f) }, onStep = {}
        )
        ResultActionRow(
            canPost = true, canSave = true, isSaving = false, isBusy = false, onDetails = {}, onPost = {}, onSave = {}, onCompare = {}, onMore = {}
        )
    }
}
