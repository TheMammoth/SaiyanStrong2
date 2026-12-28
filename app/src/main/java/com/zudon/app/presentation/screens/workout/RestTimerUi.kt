package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaDialog
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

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
        Text(exerciseName, style = ZudonType.Heading, color = colors.ink)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            CleanBoxes { SmallButton("−15 s", { seconds = (seconds - 15).coerceAtLeast(10) }) }
            FitText(
                formatRestLabel(seconds), ZudonType.MovingNumber.copy(fontSize = 30.sp, lineHeight = 36.sp), colors.ink,
                Modifier.weight(1f), centered = true
            )
            CleanBoxes { SmallButton("+15 s", { seconds = (seconds + 15).coerceAtMost(600) }) }
        }
        Text("Default ${formatRestLabel(defaultSeconds)}, set in Settings", style = ZudonType.Small, color = colors.muted)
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
