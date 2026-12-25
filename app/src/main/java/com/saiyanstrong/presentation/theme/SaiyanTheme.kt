package com.saiyanstrong.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.saiyanstrong.domain.model.AppLook
import com.saiyanstrong.domain.model.Appearance
import com.saiyanstrong.domain.model.SaiyanStage

/** Old name for the highlight colour, now always ink (removed in prompt 9). */
val LocalSaiyanAccent = staticCompositionLocalOf { MangaNight.ink }

/** The Look part of the settings: day or night, moving panels, sound words. */
val LocalAppearance = staticCompositionLocalOf { Appearance() }

@Composable
@ReadOnlyComposable
fun AppLook.isNight(): Boolean = when (this) {
    AppLook.DAY -> false
    AppLook.NIGHT -> true
    AppLook.PHONE -> isSystemInDarkTheme()
}

/** The manga theme in its day or night edition. [stage] only colours the dot and path in videos. */
@Composable
fun SaiyanTheme(stage: SaiyanStage? = null, appearance: Appearance = Appearance(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalAppearance provides appearance,
        LocalVideoAccent provides VideoColors.accentFor(stage ?: SaiyanStage.BASE),
    ) {
        MangaEdition(if (appearance.look.isNight()) MangaNight else MangaDay, content)
    }
}

/** For what stays dark in both editions: video screens, share cards, the bottom bar and the rest bar. */
@Composable
fun AlwaysNight(content: @Composable () -> Unit) = MangaEdition(MangaNight) {
    CompositionLocalProvider(LocalContentColor provides MangaNight.ink, content = content)
}

/** For the share cards: the day edition, whatever the setting. */
@Composable
fun AlwaysDay(content: @Composable () -> Unit) = MangaEdition(MangaDay) {
    CompositionLocalProvider(LocalContentColor provides MangaDay.ink, content = content)
}

/** For what stands on a solid ink box, like a logged set: ink and panel swap places. */
@Composable
fun OnInk(content: @Composable () -> Unit) {
    val page = LocalManga.current
    // The other edition has the grey and the red that are readable on this ink.
    val other = if (page.isNight) MangaDay else MangaNight
    val colors = page.copy(paper = page.ink, panel = page.ink, ink = page.onInk, onInk = page.ink, redText = other.redText, muted = other.muted)
    CompositionLocalProvider(
        LocalManga provides colors, LocalSaiyanAccent provides colors.ink, LocalContentColor provides colors.ink, content = content
    )
}

/** For a sheet, a menu or a dialog that is opened from inside [OnInk]: the normal colours again. */
@Composable
fun OnPage(content: @Composable () -> Unit) {
    val colors = if (LocalManga.current.isNight) MangaNight else MangaDay
    CompositionLocalProvider(
        LocalManga provides colors, LocalSaiyanAccent provides colors.ink, LocalContentColor provides colors.ink, content = content
    )
}

@Composable
private fun MangaEdition(colors: MangaColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalManga provides colors, LocalSaiyanAccent provides colors.ink) {
        MaterialTheme(
            colorScheme = if (colors.isNight) NightScheme else DayScheme,
            typography = SaiyanTypography, shapes = SaiyanShapes, content = content
        )
    }
}

private val DayScheme = schemeOf(MangaDay)
private val NightScheme = schemeOf(MangaNight)

private fun schemeOf(c: MangaColors): ColorScheme = (if (c.isNight) darkColorScheme() else lightColorScheme()).copy(
    primary = c.ink,
    onPrimary = c.onInk,
    primaryContainer = c.ink,
    onPrimaryContainer = c.onInk,
    secondary = c.red,
    onSecondary = c.onRed,
    secondaryContainer = c.ink,
    onSecondaryContainer = c.onInk,
    tertiary = c.ink,
    onTertiary = c.onInk,
    background = c.paper,
    onBackground = c.ink,
    surface = c.panel,
    onSurface = c.ink,
    surfaceVariant = c.panel,
    onSurfaceVariant = c.muted,
    surfaceTint = c.panel,
    inverseSurface = c.ink,
    inverseOnSurface = c.onInk,
    inversePrimary = c.onInk,
    surfaceBright = c.panel,
    surfaceDim = c.paper,
    surfaceContainer = c.panel,
    surfaceContainerHigh = c.panel,
    surfaceContainerHighest = c.panel,
    surfaceContainerLow = c.panel,
    surfaceContainerLowest = c.panel,
    outline = c.ink,
    outlineVariant = c.ink,
    error = c.redText,
    onError = c.onRed,
)
