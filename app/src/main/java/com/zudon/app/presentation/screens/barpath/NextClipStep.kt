package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.SaiyanTheme
import com.zudon.app.presentation.theme.SaiyanType

/** Saved, and there are more videos in the list on Home. */
@Composable
internal fun NextClipStep(left: Int, onNext: () -> Unit, onDone: () -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
) {
    FitText("Saved", SaiyanType.Display, LocalManga.current.ink)
    MangaButton("Next video, $left left", onNext, Modifier.fillMaxWidth().padding(top = 12.dp), seed = "next video")
    SecondaryButton("Back to Home", onDone, Modifier.fillMaxWidth())
}

@ScreenPreviews
@Composable
private fun NextClipPreview() = SaiyanTheme { AlwaysNight { NextClipStep(2, {}, {}) } }
