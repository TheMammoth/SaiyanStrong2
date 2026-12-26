package com.saiyanstrong.presentation.screens.coach

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** Loading, an error or an empty list, in the middle of the page. An error gets a "!". */
@Composable
internal fun CoachMessage(text: String, isError: Boolean = false) {
    val colors = LocalManga.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            if (isError) "! $text" else text, style = SaiyanType.Body, color = if (isError) colors.redText else colors.muted,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp)
        )
    }
}

@Composable
internal fun CoachSnackbars(state: SnackbarHostState) = SnackbarHost(state) { data ->
    val colors = LocalManga.current
    Snackbar(snackbarData = data, containerColor = colors.ink, contentColor = colors.onInk, actionColor = colors.onInk)
}
