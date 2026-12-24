package com.saiyanstrong.presentation.screens.workout

import androidx.compose.ui.graphics.Color
import com.saiyanstrong.presentation.components.dialogBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.AlwaysNight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

// ── Rest timer bar ────────────────────────────────────────────────────────────

@Composable
internal fun RestTimerBar(
    secondsRemaining: Int,
    totalSeconds: Int,
    onSkipRest: () -> Unit,
    onAdjust: (Int) -> Unit,
    modifier: Modifier = Modifier
) = AlwaysNight {
    val colors = LocalManga.current
    val fraction = secondsRemaining.toFloat() / totalSeconds.coerceAtLeast(1)
    // Always dark, in both editions.
    Column(modifier.fillMaxWidth().background(colors.paper).border(3.dp, colors.ink).padding(6.dp)) {
        // Slim draining bar with the countdown centered on top (Strong-style)
        Box(
            Modifier.fillMaxWidth().height(40.dp)
                .clip(ButtonShape)
                .background(ArmorRaised)
                .border(2.dp, colors.ink)
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .background(colors.red)
            )
            Text(
                "Rest ${formatElapsed(secondsRemaining)}",
                style = SaiyanType.MovingNumber.copy(fontSize = 17.sp),
                color = colors.onRed,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onAdjust(-30) }) { Text("−30 s", style = SaiyanType.Body, color = TextHigh) }
            TextButton(onClick = { onAdjust(30) })  { Text("+30 s", style = SaiyanType.Body, color = TextHigh) }
            TextButton(onClick = onSkipRest)        { Text("Skip", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = TextHigh) }
        }
    }
}

// ── Per-exercise rest timer dialog ───────────────────────────────────────────

@Composable
internal fun RestTimerDialog(
    exerciseName: String,
    currentSeconds: Int?,
    defaultSeconds: Int,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var seconds by remember { mutableStateOf(currentSeconds ?: defaultSeconds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dialogBox("rest timer"), containerColor = Color.Transparent,
        titleContentColor = TextHigh,
        title = { Text("REST TIMER", style = SaiyanType.Title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(exerciseName, style = SaiyanType.Heading, color = TextHigh)
                Row(
                    Modifier.padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { seconds = (seconds - 15).coerceAtLeast(10) }) {
                        Text("−15 s", style = SaiyanType.Body, color = TextHigh)
                    }
                    Text(
                        formatRestLabel(seconds),
                        style = SaiyanType.MovingNumber.copy(fontSize = 30.sp, lineHeight = 36.sp), color = TextHigh,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    TextButton(onClick = { seconds = (seconds + 15).coerceAtMost(600) }) {
                        Text("+15 s", style = SaiyanType.Body, color = TextHigh)
                    }
                }
                Text(
                    "Default ${formatRestLabel(defaultSeconds)}, set in Settings",
                    style = SaiyanType.Small, color = TextMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(seconds); onDismiss() }) {
                Text("Save", style = SaiyanType.Body.copy(fontWeight = FontWeight.Bold), color = TextHigh)
            }
        },
        dismissButton = {
            TextButton(onClick = { onSave(null); onDismiss() }) {
                Text("Use default", style = SaiyanType.Body, color = TextMuted)
            }
        }
    )
}

@Composable
internal fun RestLabel(label: String) =
    Text("Rest $label", style = SaiyanType.Small, color = TextMuted,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp))

internal fun formatElapsed(totalSeconds: Int): String {
    val h = totalSeconds / 3600; val m = (totalSeconds % 3600) / 60; val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

internal fun formatRestLabel(seconds: Int): String {
    val m = seconds / 60; val s = seconds % 60
    return if (s == 0) "$m:00" else "%d:%02d".format(m, s)
}
