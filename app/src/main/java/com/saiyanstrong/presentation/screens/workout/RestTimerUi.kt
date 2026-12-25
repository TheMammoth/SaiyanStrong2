package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.RunningRest
import com.saiyanstrong.domain.model.SkippedRest
import com.saiyanstrong.presentation.components.Burst
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.AlwaysNight
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

/** At the bottom of the workout, dark in both editions. [seconds] is only read here, so a second redraws nothing else. */
@Composable
internal fun RestBar(
    seconds: () -> Int?,
    isOver: Boolean,
    skipped: SkippedRest?,
    onSkip: () -> Unit,
    onUndoSkip: () -> Unit,
    onAdjust: (Int) -> Unit,
    modifier: Modifier = Modifier
) = AlwaysNight {
    val colors = LocalManga.current
    Box(
        modifier.fillMaxWidth().background(colors.paper).heightIn(min = 88.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val secondsRemaining = seconds()
        if (isOver) {
            Burst(padding = PaddingValues(horizontal = 44.dp, vertical = 20.dp)) { Text("GO!", style = SaiyanType.Title, color = colors.ink) }
        } else if (skipped != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Rest skipped", style = SaiyanType.Heading, color = colors.ink, modifier = Modifier.weight(1f))
                if (skipped.canUndo) SmallButton("Undo", onUndoSkip, solid = true)
            }
        } else if (secondsRemaining != null) {
            val time = @Composable { timeModifier: Modifier ->
                Column(timeModifier) {
                    Text("Rest", style = SaiyanType.Body, color = colors.ink)
                    FitText(formatElapsed(secondsRemaining), SaiyanType.MovingNumber.copy(fontSize = 38.sp, lineHeight = 44.sp), colors.ink)
                }
            }
            val buttons = @Composable { buttonModifier: Modifier ->
                SmallButton("−30 s", { onAdjust(-30) }, buttonModifier)
                SmallButton("+30 s", { onAdjust(30) }, buttonModifier)
                SmallButton("Skip", onSkip, buttonModifier, solid = true)
            }
            if (isBigText()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                time(Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f)) }
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                time(Modifier.weight(1f))
                buttons(Modifier)
            }
        }
    }
}

/** An exercise's own rest time; "Use default" clears it. */
@Composable
internal fun RestTimerDialog(
    exerciseName: String,
    currentSeconds: Int?,
    defaultSeconds: Int,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var seconds by remember { mutableIntStateOf(currentSeconds ?: defaultSeconds) }
    MangaDialog(
        "Rest timer", onDismiss,
        buttons = {
            SmallButton("Use default", { onSave(null); onDismiss() }, Modifier.weight(1f))
            SmallButton("Save", { onSave(seconds); onDismiss() }, Modifier.weight(1f), solid = true)
        }
    ) {
        val colors = LocalManga.current
        Text(exerciseName, style = SaiyanType.Heading, color = colors.ink)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            SmallButton("−15 s", { seconds = (seconds - 15).coerceAtLeast(10) })
            FitText(
                formatRestLabel(seconds), SaiyanType.MovingNumber.copy(fontSize = 30.sp, lineHeight = 36.sp), colors.ink,
                Modifier.weight(1f), centered = true
            )
            SmallButton("+15 s", { seconds = (seconds + 15).coerceAtMost(600) })
        }
        Text("Default ${formatRestLabel(defaultSeconds)}, set in Settings", style = SaiyanType.Small, color = colors.muted)
    }
}

internal fun formatElapsed(totalSeconds: Int): String {
    val h = totalSeconds / 3600; val m = (totalSeconds % 3600) / 60; val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

internal fun formatRestLabel(seconds: Int): String {
    val m = seconds / 60; val s = seconds % 60
    return if (s == 0) "$m:00" else "%d:%02d".format(m, s)
}

@Preview
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun RestBarPreview() = SaiyanTheme {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RestBar({ 84 }, isOver = false, skipped = null, {}, {}, {})
        RestBar({ 600 }, isOver = false, skipped = null, {}, {}, {})
        RestBar({ null }, isOver = true, skipped = null, {}, {}, {})
        RestBar({ null }, isOver = false, skipped = SkippedRest(RunningRest(1, 0, null), canUndo = true), {}, {}, {})
    }
}
