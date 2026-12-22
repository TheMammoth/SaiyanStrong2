package com.saiyanstrong.presentation.theme

import androidx.compose.animation.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.saiyanstrong.domain.model.SaiyanStage

/** The accent for a Saiyan stage: the app transforms as the user evolves. */
fun accentFor(stage: SaiyanStage): Color = when (stage) {
    SaiyanStage.BASE -> AccentBase
    SaiyanStage.SSJ1, SaiyanStage.SSJ2, SaiyanStage.SSJ3 -> KiGold
    SaiyanStage.SSJ_GOD -> AccentGod
    SaiyanStage.ULTRA -> AccentUltra
}

/** The current stage accent. Read it for highlights, selected states and the Power Level. */
val LocalSaiyanAccent = staticCompositionLocalOf { KiGold }

/**
 * Dark-only Saiyan theme. [stage] null = not known yet (first frame): shown with the Base accent and
 * snapped, not animated, to the real stage once it arrives; later stage changes animate (evolving).
 */
@Composable
fun SaiyanTheme(stage: SaiyanStage? = null, content: @Composable () -> Unit) {
    val accent = remember { Animatable(accentFor(stage ?: SaiyanStage.BASE)) }
    val known = remember { booleanArrayOf(stage != null) }
    LaunchedEffect(stage) {
        if (stage == null) return@LaunchedEffect
        val target = accentFor(stage)
        if (known[0]) accent.animateTo(target, tween(1200)) else accent.snapTo(target)
        known[0] = true
    }
    val scheme = darkColorScheme(
        primary = accent.value,
        onPrimary = Void,
        secondary = GiOrange,
        onSecondary = Void,
        tertiary = ScouterGreen,
        onTertiary = Void,
        background = Void,
        onBackground = TextHigh,
        surface = Armor,
        onSurface = TextHigh,
        surfaceVariant = ArmorRaised,
        onSurfaceVariant = TextMuted,
        surfaceContainer = Armor,
        surfaceContainerHigh = ArmorRaised,
        surfaceContainerLow = Void,
        outline = TextMuted.copy(alpha = 0.5f),
        outlineVariant = Hairline,
        error = Danger,
        onError = Void,
    )
    CompositionLocalProvider(LocalSaiyanAccent provides accent.value) {
        MaterialTheme(colorScheme = scheme, typography = SaiyanTypography, shapes = SaiyanShapes, content = content)
    }
}
