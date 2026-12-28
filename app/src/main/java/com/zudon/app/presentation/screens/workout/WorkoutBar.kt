package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.domain.model.RunningRest
import com.zudon.app.domain.model.SkippedRest
import com.zudon.app.presentation.components.Burst
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

internal val BarSidePadding = 12.dp
private const val TOO_SOON_MS = 1_000L

/** After a tick something else stands in its place, so the second tap of a double tap must not count. */
internal fun isTooSoon(lastSetMs: Long?, nowMs: Long): Boolean = lastSetMs != null && nowMs - lastSetMs in 0 until TOO_SOON_MS

/** The part of the rest that is left, 0 to 1. With +30 it can be longer than it was: then the bar is full. */
internal fun restFraction(secondsLeft: Int, totalSec: Int): Float =
    if (secondsLeft <= 0) 0f else secondsLeft.toFloat() / maxOf(totalSec, secondsLeft)

/**
 * At the bottom of the workout, dark in both editions: the rest if there is one, and under it the next set with a tick, the next
 * exercise, or "All sets done". Only this bar watches what is typed. [restSeconds] is read by the time and the light part alone.
 */
@Composable
internal fun WorkoutBar(
    uiState: ActiveWorkoutUiState,
    inputs: RowInputs,
    restSeconds: () -> Int?,
    actions: WorkoutActions,
    onFinish: () -> Unit,
    /** To an exercise, and with a row to its empty kg cell. */
    onGoTo: (exerciseId: Int, rowKey: String?) -> Unit,
    /** The film button. */
    onFilm: (RowId) -> Unit,
    modifier: Modifier = Modifier
) {
    val typed by inputs.all.collectAsState()
    val content = remember(uiState, typed) { uiState.barContent(typed) }
    val hasRest = uiState.rest != null || uiState.isRestOver || uiState.skippedRest != null
    if (content == null && !hasRest) return
    val lastSetMs = uiState.exerciseLogs.maxOfOrNull { log -> log.sets.maxOfOrNull { it.timestampMs } ?: 0L }
    fun ifNotTooSoon(action: () -> Unit) {
        if (!isTooSoon(lastSetMs, System.currentTimeMillis())) action()
    }
    AlwaysNight { CleanBoxes {
        val colors = LocalManga.current
        Column(modifier.fillMaxWidth().background(colors.paper)) {
            BarLine()
            if (hasRest) RestPart(uiState, restSeconds, actions)
            if (hasRest && content != null) BarLine()
            when (content) {
                is BarContent.NextSet -> NextSet(
                    content, restExerciseId = uiState.rest?.exerciseId,
                    onTick = { kg ->
                        val values = content.values
                        ifNotTooSoon { actions.onTickInBar(content.row.exerciseId, content.row.key, kg, values.reps, values.rpe, values.isFailure) }
                    },
                    onFilm = { ifNotTooSoon { onFilm(content.row) } }.takeIf { content.row.exerciseId in uiState.filmable },
                    onTypeKg = { ifNotTooSoon { onGoTo(content.row.exerciseId, content.row.key) } }
                )
                is BarContent.NextExercise -> TwoLines(content.doneName?.let { "$it is done" }, "Next: ${content.name}") {
                    SmallButton("Open", { ifNotTooSoon { onGoTo(content.exerciseId, null) } }, solid = true)
                }
                BarContent.AllDone -> TwoLines(null, "All sets done") {
                    val finish = { ifNotTooSoon(onFinish) }
                    if (uiState.rest != null) SmallButton("Finish", finish) else MangaButton("Finish", finish)
                }
                null -> Unit
            }
        }
    } }
}

@Composable
internal fun BarLine() = Box(Modifier.fillMaxWidth().height(3.dp).background(LocalManga.current.ink))

@Composable
private fun RestPart(uiState: ActiveWorkoutUiState, seconds: () -> Int?, actions: WorkoutActions) {
    val colors = LocalManga.current
    val size = Modifier.fillMaxWidth().heightIn(min = 72.dp)
    val padding = Modifier.padding(horizontal = BarSidePadding, vertical = 8.dp)
    val rest = uiState.rest
    val skipped = uiState.skippedRest
    when {
        rest != null -> RunningRestPart(rest, seconds, actions, size, padding)
        skipped != null -> Row(size.then(padding), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text("Rest skipped", style = ZudonType.Heading, color = colors.ink, modifier = Modifier.weight(1f))
            if (skipped.canUndo) SmallButton("Undo", actions::onUndoSkipRest, solid = true)
        }
        else -> Box(size.then(padding), contentAlignment = Alignment.Center) { GoBurst() }
    }
}

@Composable
internal fun GoBurst() = Burst(padding = PaddingValues(horizontal = 44.dp, vertical = 20.dp)) {
    Text("GO!", style = ZudonType.Title, color = LocalManga.current.ink)
}

@Composable
private fun RunningRestPart(
    rest: RunningRest, seconds: () -> Int?, actions: WorkoutActions, size: Modifier, padding: Modifier
) = RestLight(rest, seconds, size, padding) { lightWidth ->
    val time = @Composable { timeModifier: Modifier -> RestTime(seconds, lightWidth, timeModifier) }
    val buttons = @Composable { buttonModifier: Modifier ->
        SmallButton("−30", { actions.onAdjustRestTimer(-30) }, buttonModifier)
        SmallButton("+30", { actions.onAdjustRestTimer(30) }, buttonModifier)
        SmallButton("Skip", actions::onSkipRest, buttonModifier)
    }
    if (isBigText()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        time(Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f)) }
    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        time(Modifier.weight(1f))
        buttons(Modifier)
    }
}

/** The light part behind [content] is what is left of the rest; it shrinks to the left. */
@Composable
internal fun RestLight(
    rest: RunningRest, seconds: () -> Int?, size: Modifier, padding: Modifier, content: @Composable (lightWidth: () -> Float) -> Unit
) {
    val light = LocalManga.current.ink
    var barWidth by remember { mutableIntStateOf(0) }
    val lightWidth = { barWidth * restFraction(seconds() ?: 0, rest.totalSec) }
    Box(
        size.onSizeChanged { barWidth = it.width }.drawBehind { drawRect(light, size = Size(lightWidth(), this.size.height)) }.then(padding),
        contentAlignment = Alignment.CenterStart
    ) { content(lightWidth) }
}

/** The big time of a bar: the rest, or how long the workout goes on. */
internal val BarTimeStyle = ZudonType.MovingNumber.copy(fontSize = 38.sp, lineHeight = 44.sp)

@Composable
internal fun RestTime(seconds: () -> Int?, lightWidth: () -> Float, modifier: Modifier = Modifier) =
    RestText(formatElapsed(seconds() ?: 0), BarTimeStyle, lightWidth, modifier)

/**
 * Drawn twice, dark on the light part and light on the dark part, so it can be read wherever the edge is. It has to start
 * [BarSidePadding] from the left of the bar.
 */
@Composable
internal fun RestText(text: String, style: TextStyle, lightWidth: () -> Float, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Box(modifier) {
        FitText(
            text, style, colors.ink,
            Modifier.fillMaxWidth().drawWithContent { clipRect(left = (lightWidth() - BarSidePadding.toPx()).coerceIn(0f, size.width)) { this@drawWithContent.drawContent() } }
        )
        FitText(
            text, style, colors.onInk,
            Modifier.fillMaxWidth().clearAndSetSemantics {}
                .drawWithContent { clipRect(right = (lightWidth() - BarSidePadding.toPx()).coerceIn(0f, size.width)) { this@drawWithContent.drawContent() } }
        )
    }
}

@Composable
private fun NextSet(
    content: BarContent.NextSet, restExerciseId: Int?, onTick: (kg: Double) -> Unit,
    /** null = the lift can't be filmed. */
    onFilm: (() -> Unit)?,
    onTypeKg: () -> Unit
) {
    val colors = LocalManga.current
    val isResting = restExerciseId != null
    val kg = content.values.kg
    val where = when (restExerciseId) {
        null -> "${content.exerciseName}, ${content.place}"
        content.row.exerciseId -> "Next, ${content.place}"
        else -> "Next: ${content.exerciseName}, ${content.place}" // the superset goes on with another one
    }
    TwoLines(where, content.values.text ?: "Type the kg", onClick = onTypeKg.takeIf { kg == null }) {
        if (onFilm != null) Box(
            Modifier.size(56.dp).cutBox("bar film", colors.panel, colors.ink, 3.dp)
                .clickable(role = Role.Button) { if (kg == null) onTypeKg() else onFilm() },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Videocam, contentDescription = "Film this set", tint = colors.ink, modifier = Modifier.size(28.dp)) }
        // One red button: while he rests the tick isn't the main thing.
        Box(
            Modifier.size(width = if (isResting) 68.dp else 88.dp, height = 56.dp)
                .cutBox("bar tick", if (isResting) colors.panel else colors.red, colors.ink, 3.dp)
                .clickable(role = Role.Button) { if (kg == null) onTypeKg() else onTick(kg) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Check, contentDescription = "Log this set", tint = if (isResting) colors.ink else colors.onRed,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun TwoLines(small: String?, big: String, onClick: (() -> Unit)? = null, button: @Composable () -> Unit) {
    val colors = LocalManga.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = BarSidePadding, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))) {
            if (small != null) Text(small, style = ZudonType.Small, color = colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            FitText(big, ZudonType.Title, colors.ink, maxLines = 2)
        }
        button()
    }
}

@Preview
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun WorkoutBarPreview() = ZudonTheme {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val rest = RunningRest(1, 0, null, totalSec = 240)
        val bar = @Composable { state: ActiveWorkoutUiState, seconds: Int? -> WorkoutBar(state, RowInputs(), { seconds }, NoActions, {}, { _, _ -> }, {}) }
        bar(barPreviewState.copy(rest = rest), 139)
        bar(barPreviewState.copy(rest = rest), 20)
        bar(barPreviewState.copy(isRestOver = true), null)
        bar(barPreviewState.copy(skippedRest = SkippedRest(rest, canUndo = true)), null)
        bar(barPreviewState, null)
        bar(barPreviewState.copy(openRows = barPreviewState.openRows - 1), null)
        bar(barPreviewState.copy(openRows = emptyMap()), null)
    }
}
