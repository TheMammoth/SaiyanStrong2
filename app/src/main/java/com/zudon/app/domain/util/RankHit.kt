package com.zudon.app.domain.util

import com.zudon.app.domain.model.ZudonStage
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Seconds from the start of the panel of a new rank: when the plates are on the bar, and how long they fly before that. */
internal const val RANK_HIT_S = 0.5f
private const val PLATE_FLY_S = 0.16f
/** The plates hit this long after the start of `plate_on.wav`, so it starts earlier than the hit. */
internal const val PLATE_SOUND_HIT_MS = 110L
internal const val PLATE_SOUND_START_S = RANK_HIT_S - PLATE_SOUND_HIT_MS / 1000f
/** From here on nothing moves any more. */
internal const val RANK_END_S = RANK_HIT_S + 0.6f
private const val STAR_S = 0.2f
private const val DIP_S = 0.22f
private const val JUMP_S = 0.1f
/** How big the box with the name is at the hit. */
internal const val NAME_JUMP = 1.35f

/**
 * How hard the new plates hit the bar: `CLANK` of docs/ranks/preview.html, a little heavier with every level but always much less
 * than a new level. All functions get the seconds since the panel started. Pure.
 *
 * [starPoints] = the points of the star at each plate. [dipDp] = how far the bar gives way.
 */
data class RankHit(val shakeDp: Float, val starPoints: Int, val dipDp: Float) {
    private fun since(seconds: Float) = seconds - RANK_HIT_S

    /** The new picture and the new name. */
    fun isOn(seconds: Float): Boolean = seconds >= RANK_HIT_S

    fun shakeXDp(seconds: Float): Float =
        if (!isOn(seconds) || seconds >= RANK_END_S) 0f else since(seconds).let { sin(it * 90) * shakeDp * exp(-it * 11) }

    fun dipYDp(seconds: Float): Float =
        if (!isOn(seconds) || since(seconds) >= DIP_S) 0f else sin(since(seconds) / DIP_S * PI.toFloat()) * dipDp

    /** How much of its way a plate still has to go, 1 to 0; null = it doesn't fly. */
    fun plateWay(seconds: Float): Float? {
        if (isOn(seconds) || seconds <= RANK_HIT_S - PLATE_FLY_S) return null
        val flown = 1 - (RANK_HIT_S - seconds) / PLATE_FLY_S
        return 1 - flown * flown
    }

    /** The age of the stars, 0 to 1; null = there are none. */
    fun starAge(seconds: Float): Float? = (since(seconds) / STAR_S).takeIf { it >= 0 && it < 1 }

    fun nameScale(seconds: Float): Float =
        if (!isOn(seconds) || since(seconds) >= JUMP_S) 1f else NAME_JUMP - since(seconds) / JUMP_S * (NAME_JUMP - 1)
}

/** Cosmic has no ranks, so it's never used. */
fun rankHitOf(stage: ZudonStage): RankHit = when (stage) {
    ZudonStage.HUMAN -> RankHit(2f, 5, 2f)
    ZudonStage.PEAK_HUMAN -> RankHit(2.4f, 6, 2.4f)
    ZudonStage.ENHANCED_HUMAN -> RankHit(2.8f, 7, 2.8f)
    ZudonStage.SUPERHUMAN -> RankHit(3.3f, 8, 3.2f)
    ZudonStage.TITAN -> RankHit(3.9f, 9, 3.6f)
    ZudonStage.MYTHIC -> RankHit(4.5f, 10, 4f)
    ZudonStage.PLANETARY, ZudonStage.COSMIC -> RankHit(5f, 11, 4.5f)
}

private const val PANEL_DP = 190f
/** On its side the panel never takes more of the screen than this. */
private const val MOST_OF_SCREEN = 0.6f
/** The bar with all plates: its width by its height, and the room around it. */
private const val BAR_SHAPE = 228f / 100f
private const val BAR_ROOM = 24f

/** The height of the panel in dp: higher when it's wide, and when big text makes the name [extraNameDp] higher. */
internal fun rankPanelHeightDp(widthDp: Float, screenHeightDp: Float, extraNameDp: Float): Float {
    val picture = (widthDp - BAR_ROOM) / BAR_SHAPE + BAR_ROOM
    return maxOf(PANEL_DP, min(picture, screenHeightDp * MOST_OF_SCREEN)) + maxOf(0f, extraNameDp)
}

/** How much smaller the name has to be, so its box stays in the panel also when it jumps. All in the same unit. */
internal fun rankNameShrink(textWidth: Float, boxPadding: Float, panelWidth: Float, room: Float): Float =
    (((panelWidth - 2 * room) / NAME_JUMP - boxPadding) / textWidth).coerceIn(0.1f, 1f)
