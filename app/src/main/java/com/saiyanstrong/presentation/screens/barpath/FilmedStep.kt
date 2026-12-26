package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.DeleteButton
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.screens.workout.formatElapsed
import com.saiyanstrong.presentation.theme.AlwaysNight
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.SizeFormatter

/** After STOP: the set is ticked, the rest runs and the video is safe. What now? */
@Composable
internal fun FilmedStep(
    set: WorkoutSetUi, filmed: FilmedUi,
    /** The video is being moved; a moment. */
    isBusy: Boolean,
    onLater: () -> Unit, onAnalyseNow: () -> Unit, onThrowAway: () -> Unit
) {
    val colors = LocalManga.current
    var asksThrowAway by remember { mutableStateOf(false) }
    if (asksThrowAway) ConfirmDialog(
        title = "Throw this video away?", message = "Set ${set.setNumber} stays ticked.",
        confirmLabel = "Throw away", dismissLabel = "Keep it", onConfirm = onThrowAway, onDismiss = { asksThrowAway = false }
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FitText("Set ${set.setNumber} is filmed", SaiyanType.Display, colors.ink)
        Text(set.load, style = SaiyanType.Title, color = colors.ink)
        Text(
            listOfNotNull(
                filmed.lengthMs.takeIf { it > 0 }?.let { formatElapsed((it / 1000).toInt()) }, SizeFormatter.format(filmed.sizeBytes)
            ).joinToString(" · "),
            style = SaiyanType.Body, color = colors.muted
        )
        filmed.problem?.let { WarningBox(it, "video not kept") }
        MangaButton("Later", onLater, Modifier.fillMaxWidth().padding(top = 12.dp), enabled = !isBusy)
        SecondaryButton("Analyse now", { if (!isBusy) onAnalyseNow() }, Modifier.fillMaxWidth())
        DeleteButton("Throw away", { if (!isBusy) asksThrowAway = true }, Modifier.padding(top = 12.dp))
    }
}

@ScreenPreviews
@Composable
private fun FilmedStepPreview() = SaiyanTheme {
    AlwaysNight { FilmedStep(WorkoutSetUi(3, "Deadlift", "140 kg × 5", isTicked = true), FilmedUi(24_000, 48_000_000), false, {}, {}, {}) }
}

@ScreenPreviews
@Composable
private fun NotKeptPreview() = SaiyanTheme {
    AlwaysNight {
        FilmedStep(
            WorkoutSetUi(3, "Deadlift", "140 kg × 5", isTicked = true),
            FilmedUi(24_000, 48_000_000, "There isn't enough space on the phone to keep this video for later."), false, {}, {}, {}
        )
    }
}
