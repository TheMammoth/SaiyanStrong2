package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.presentation.screens.workout.formatElapsed
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import kotlinx.coroutines.flow.StateFlow

/** The rest that runs while the user works on the video. It stays when the rest is over, so the picture under it doesn't jump. */
@Composable
internal fun RestStrip(restSeconds: StateFlow<Int?>) {
    val seconds by restSeconds.collectAsStateWithLifecycle()
    var hadRest by rememberSaveable { mutableStateOf(false) }
    SideEffect { if (seconds != null) hadRest = true }
    if (seconds == null && !hadRest) return
    val colors = LocalManga.current
    Text(
        seconds?.let { "Rest ${formatElapsed(it)}" } ?: "Rest is over",
        style = SaiyanType.Small, color = colors.ink, textAlign = TextAlign.Center, maxLines = 1,
        modifier = Modifier.fillMaxWidth().background(colors.panel).padding(vertical = 4.dp)
    )
}
