package com.zudon.app.domain.util

import com.zudon.app.domain.model.ZudonStage
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** When the new body lands, in seconds after the page opened, and how long he comes at you before that. */
internal const val LAND_S = 0.55f
private const val FALL_S = 0.2f
private const val FLASH_S = 0.05f
private const val CRACK_S = 0.12f
private const val SLAM_S = 0.09f
private const val NAME_WAIT_S = 0.12f
private const val NAME_S = 0.12f
/** A shake below this many dp can't be seen. */
private const val STILL_DP = 0.25f

/**
 * How hard a new level lands: `HIT` of docs/new_levels/preview.html. All functions get the seconds since the page opened. Pure.
 *
 * [calm] = how fast the shaking ends. [fromScale] = how big he is when he comes. [reach] = how far the cracks go through the old
 * panel, 1 = its height.
 */
data class LevelHit(
    val word: String, val wordSp: Int, val shakeDp: Float, val calm: Float, val holdS: Float, val fromScale: Float, val cracks: Int,
    val reach: Float, val splinters: Int, val tiltDegrees: Float, val vibrationMs: Long, val vibrationStrength: Int
) {
    /** The splinters are gone after this, counted from the hit. */
    val splintersS: Float = 0.45f + shakeDp * 0.012f

    /** From here on nothing moves any more: cracks, tilt, word and name stay. */
    val endS: Float = LAND_S + max(splintersS, holdS + ln(shakeDp / STILL_DP) / calm)

    /** Below 0 = not landed yet. */
    fun since(seconds: Float): Float = seconds - LAND_S

    private fun fallen(seconds: Float) = ((since(seconds) + FALL_S) / FALL_S).coerceIn(0f, 1f)

    fun panelScale(seconds: Float): Float = fromScale + (1 - fromScale) * fallen(seconds).pow(3)

    fun panelAlpha(seconds: Float): Float = min(1f, fallen(seconds) * 2.5f)

    /** One time only, or it could cause a seizure. */
    fun isWhite(seconds: Float): Boolean = since(seconds).let { it >= 0 && it < min(FLASH_S, holdS) }

    /** After the hit everything stands still for [holdS]. */
    private fun moving(seconds: Float) = max(0f, since(seconds) - holdS)

    private fun shake(seconds: Float) =
        if (since(seconds) < holdS || seconds >= endS) 0f else exp(-moving(seconds) * calm) * shakeDp

    fun shakeXDp(seconds: Float): Float = sin(moving(seconds) * 95) * shake(seconds)

    fun shakeYDp(seconds: Float): Float = cos(moving(seconds) * 80) * shake(seconds) * 0.8f

    /** 0 to 1. */
    fun crackGrowth(seconds: Float): Float = min(1f, moving(seconds) / CRACK_S)

    /** The old panel is pushed to this angle. */
    fun tilt(seconds: Float): Float = -tiltDegrees * (1 - (1 - crackGrowth(seconds)).pow(3))

    /** 0 = no word yet. */
    fun wordScale(seconds: Float): Float = since(seconds).let {
        if (it < 0) 0f else if (it < SLAM_S) 1.8f - it / SLAM_S * 0.8f else 1f
    }

    fun nameAlpha(seconds: Float): Float = ((since(seconds) - NAME_WAIT_S) / NAME_S).coerceIn(0f, 1f)
}

/** The higher the level, the heavier. Nobody gets to [ZudonStage.HUMAN], so it has the lightest one. */
fun hitOf(stage: ZudonStage): LevelHit = when (stage) {
    ZudonStage.HUMAN, ZudonStage.PEAK_HUMAN -> LevelHit("ドン", 52, 4f, 9f, 0.03f, 1.25f, 2, 0.20f, 6, 0f, 60, 120)
    ZudonStage.ENHANCED_HUMAN -> LevelHit("バン", 60, 6f, 8f, 0.04f, 1.35f, 3, 0.28f, 10, 0.4f, 90, 150)
    ZudonStage.SUPERHUMAN -> LevelHit("ドカン", 64, 9f, 7f, 0.05f, 1.5f, 4, 0.38f, 14, 0.8f, 120, 180)
    ZudonStage.TITAN -> LevelHit("ズドン", 72, 13f, 6f, 0.07f, 1.65f, 6, 0.50f, 18, 1.3f, 160, 210)
    ZudonStage.MYTHIC -> LevelHit("ズドン", 82, 17f, 5.2f, 0.08f, 1.8f, 7, 0.64f, 24, 1.8f, 200, 230)
    ZudonStage.PLANETARY -> LevelHit("ドゴォ", 90, 22f, 4.6f, 0.10f, 2.0f, 9, 0.80f, 30, 2.4f, 260, 255)
    ZudonStage.COSMIC -> LevelHit("ドゴォ", 100, 28f, 4f, 0.12f, 2.3f, 12, 1.0f, 38, 3f, 320, 255)
}

/** The place of the sound word in the new panel, in dp: the signs stand under each other at the right edge. */
internal object HitWord {
    const val TOP = 22f
    const val SIDE = 16f
    /** From one sign to the next, in parts of their size. */
    const val STEP = 1.02f
    /** The middle of the first sign, from the right edge without [SIDE], in parts of the size. */
    const val MIDDLE = 0.62f
    private const val GAP = 8f
    /** Wider, and it would cover his face. */
    private const val MOST_OF_WIDTH = 0.32f
    /** With the slant. */
    private const val WIDTH = 1.2f

    /**
     * The size in dp: [wantedDp], or as big as fits next to the name box or above it. [nameWidth] and [nameHeight] = the box with
     * its distance from the left and bottom edge of the panel.
     */
    fun sizeDp(wantedDp: Float, letters: Int, panelWidth: Float, panelHeight: Float, nameWidth: Float, nameHeight: Float): Float {
        fun fitting(width: Float, height: Float) = min((width - SIDE - GAP) / WIDTH, (height - TOP - GAP) / (STEP * letters))
        val beside = fitting(panelWidth - nameWidth, panelHeight)
        val above = fitting(panelWidth, panelHeight - nameHeight)
        return min(min(wantedDp, panelWidth * MOST_OF_WIDTH), max(beside, above)).coerceAtLeast(0f)
    }
}
