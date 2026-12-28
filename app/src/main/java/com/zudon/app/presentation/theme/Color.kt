package com.zudon.app.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The app's colours. Every pair used for text has a contrast of at least 4.5:1, so don't lower the alpha of text. */
@Immutable
data class MangaColors(
    /** Screen background. */
    val paper: Color,
    /** Panels, inputs, sheets. */
    val panel: Color,
    /** Lines, text, selected and logged things. */
    val ink: Color,
    val onInk: Color,
    /** The one main button, the tick of a logged set, a PR, a switch that is on. */
    val red: Color,
    /** Red lines, icons and text. */
    val redText: Color,
    val onRed: Color,
    /** Second text. */
    val muted: Color,
    /** Benches, machines and cables in the drawings of the exercises. */
    val machine: Color,
    /** The main muscles in the drawings of the exercises. Only for pictures, never for text or buttons. */
    val muscle: Color,
    /** The helping muscles, only for pictures too. */
    val helper: Color,
    val isNight: Boolean,
)

val MangaDay = MangaColors(
    paper = Color(0xFFF6F2E9), panel = Color(0xFFFFFFFF), ink = Color(0xFF111111), onInk = Color(0xFFFFFFFF),
    red = Color(0xFFD8001F), redText = Color(0xFFD8001F), onRed = Color(0xFFFFFFFF), muted = Color(0xFF55514A), machine = Color(0xFF9B948A),
    muscle = Color(0xFFF01030), helper = Color(0xFFFF8CA0), isNight = false,
)

val MangaNight = MangaColors(
    paper = Color(0xFF0B0A09), panel = Color(0xFF1A1816), ink = Color(0xFFF6F2E9), onInk = Color(0xFF1A1816),
    red = Color(0xFFE8142F), redText = Color(0xFFFF2C44), onRed = Color(0xFFFFFFFF), muted = Color(0xFFC9C2B4), machine = Color(0xFF8F877B),
    muscle = Color(0xFFFF2C44), helper = Color(0xFFFF93A3), isNight = true,
)

/** Fixed colours for drawings on red, the same in day and night. */
object FullColour {
    val Line = Color(0xFF111111)
    val White = Color(0xFFFFFFFF)
}

/** The edition in use here: day or night. */
val LocalManga = staticCompositionLocalOf { MangaNight }
