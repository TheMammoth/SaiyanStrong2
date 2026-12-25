package com.saiyanstrong.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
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
    /** The one main button, the tick of a logged set, a PR. */
    val red: Color,
    /** Red lines, icons and text. */
    val redText: Color,
    val onRed: Color,
    /** Second text. */
    val muted: Color,
    /** Benches, machines and cables in the drawings of the exercises. */
    val machine: Color,
    val isNight: Boolean,
)

val MangaDay = MangaColors(
    paper = Color(0xFFF6F2E9), panel = Color(0xFFFFFFFF), ink = Color(0xFF111111), onInk = Color(0xFFFFFFFF),
    red = Color(0xFFD8001F), redText = Color(0xFFD8001F), onRed = Color(0xFFFFFFFF), muted = Color(0xFF55514A), machine = Color(0xFF9B948A), isNight = false,
)

val MangaNight = MangaColors(
    paper = Color(0xFF0B0A09), panel = Color(0xFF1A1816), ink = Color(0xFFF6F2E9), onInk = Color(0xFF1A1816),
    red = Color(0xFFE8142F), redText = Color(0xFFFF2C44), onRed = Color(0xFFFFFFFF), muted = Color(0xFFC9C2B4), machine = Color(0xFF8F877B), isNight = true,
)

/** The hero's drawing at the last stage, the same in day and night. */
object FullColour {
    val Sky = Color(0xFF1976D8)
    val SkyDots = Color(0xFF155FB0)
    val Yellow = Color(0xFFFFD21F)
    val Orange = Color(0xFFFF7F1F)
    val Suit = Color(0xFF2B1A6B)
    val Line = Color(0xFF111111)
    val White = Color(0xFFFFFFFF)
}

/** The edition in use here: day or night. */
val LocalManga = staticCompositionLocalOf { MangaNight }

// ── Old names, redirected (removed in prompt 9 of docs/manga_ui_spec.md, once no screen uses them) ──
val Void: Color @Composable @ReadOnlyComposable get() = LocalManga.current.paper
val MatteBlack: Color @Composable @ReadOnlyComposable get() = LocalManga.current.paper
val Armor: Color @Composable @ReadOnlyComposable get() = LocalManga.current.panel
val ArmorRaised: Color @Composable @ReadOnlyComposable get() = LocalManga.current.panel
val SaiyanGray: Color @Composable @ReadOnlyComposable get() = LocalManga.current.panel
val TextHigh: Color @Composable @ReadOnlyComposable get() = LocalManga.current.ink
val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalManga.current.muted
val Hairline: Color @Composable @ReadOnlyComposable get() = LocalManga.current.ink
val GiOrange: Color @Composable @ReadOnlyComposable get() = LocalManga.current.red
val KiGold: Color @Composable @ReadOnlyComposable get() = LocalManga.current.ink
val NeonGreen: Color @Composable @ReadOnlyComposable get() = LocalManga.current.ink
val PowerAmber: Color @Composable @ReadOnlyComposable get() = LocalManga.current.ink
val ScouterGreen: Color @Composable @ReadOnlyComposable get() = LocalManga.current.ink
val TelemetryGreen: Color @Composable @ReadOnlyComposable get() = LocalManga.current.ink
val Danger: Color @Composable @ReadOnlyComposable get() = LocalManga.current.redText
val DangerRed: Color @Composable @ReadOnlyComposable get() = LocalManga.current.redText
