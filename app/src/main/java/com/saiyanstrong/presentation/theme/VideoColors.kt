package com.saiyanstrong.presentation.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.saiyanstrong.domain.model.SaiyanStage

/**
 * Fixed colours for everything drawn over a video. They don't follow day or night: a saved video must always
 * look the same (see VideoColorsTest).
 */
object VideoColors {
    val Dark = Color(0xFF14080B)
    val Light = Color(0xFFF7EDE4)
    val Muted = Color(0xFFB59A92)
    val Gold = Color(0xFFFFC83D)
    val Orange = Color(0xFFFF7A1A)
    val Green = Color(0xFF5CFF8A)
    val Red = Color(0xFFFF4D4D)
    /** The way down, next to a lift coloured by speed. */
    val Lowering = Color(0xFFBFD9FF)
    private val StageBase = Color(0xFFCFE3FF)
    private val StageGod = Color(0xFFFF3D5A)
    private val StageUltra = Color(0xFFD9DDE6)

    /** The colour of the dot, and of the path when it isn't coloured by speed. */
    fun accentFor(stage: SaiyanStage): Color = when (stage) {
        SaiyanStage.BASE -> StageBase
        SaiyanStage.SSJ1, SaiyanStage.SSJ2, SaiyanStage.SSJ3 -> Gold
        SaiyanStage.SSJ_GOD -> StageGod
        SaiyanStage.ULTRA -> StageUltra
    }
}

/** [VideoColors.accentFor] the user's stage. */
val LocalVideoAccent = staticCompositionLocalOf { VideoColors.accentFor(SaiyanStage.BASE) }
