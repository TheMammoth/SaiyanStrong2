package com.zudon.app.domain.util

import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import java.util.Locale

/** A new level the user hasn't seen yet: the body before and the one now. */
data class StageStep(val from: ZudonStage, val to: ZudonStage)

/** The step to show, or null. [lastShown] null = nothing was remembered yet, so there's nothing to show. */
fun stageStep(lastShown: ZudonStage?, current: ZudonStage): StageStep? =
    lastShown?.takeIf { current > it }?.let { StageStep(it, current) }

/** From the level before [stage] to it, also when it isn't reached yet; null for the first level. */
fun replayStep(stage: ZudonStage): StageStep? =
    ZudonStage.entries.getOrNull(stage.ordinal - 1)?.let { StageStep(it, stage) }

/** A saved name; null when nothing was saved, or a name from before v0.156.0. */
fun stageNamed(name: String?): ZudonStage? = ZudonStage.entries.firstOrNull { it.name == name }

/**
 * The rank whose panel has to be shown, or null. [lastShown] and [lastShownStage] null = nothing was remembered yet. A new level has
 * its own page, so with one there is no panel. Several ranks at once: only the highest.
 */
fun rankStep(lastShown: Rank?, lastShownStage: ZudonStage?, current: Rank): Rank? =
    current.takeIf { lastShown != null && it > lastShown && it.stage == lastShown.stage && it.stage <= (lastShownStage ?: it.stage) }

private const val THOUSANDS_SPACE = '\u00A0'

/** "1 000 000", never broken over two lines. */
fun powerText(power: Int): String = "%,d".format(Locale.US, power).replace(',', THOUSANDS_SPACE)

/** For the screen reader, which would read "238 000" as two numbers. */
fun spokenPower(text: String): String = text.replace(THOUSANDS_SPACE.toString(), "")

/** "265 000 to Titan III" */
fun powerLeft(power: Int): String =
    Rank.after(power)?.let { "${powerText(it.threshold - power)} to ${it.label}" } ?: "You are at the top."

/** What the hero on Home says: the power left to his next plate, or to his next body. */
fun powerBubble(power: Int): String {
    val next = Rank.after(power) ?: return "I'm made of stars. Top that!"
    val left = powerText(next.threshold - power)
    if (next.number > 1) return "$left more and I get another plate!"
    return "$left more and " + when (next.stage) {
        ZudonStage.HUMAN, ZudonStage.PEAK_HUMAN -> "I get abs!"
        ZudonStage.ENHANCED_HUMAN -> "I turn solid black!"
        ZudonStage.SUPERHUMAN -> "I get lightning and a cape!"
        ZudonStage.TITAN -> "I turn to stone!"
        ZudonStage.MYTHIC -> "I turn to gold!"
        ZudonStage.PLANETARY -> "I become a planet!"
        ZudonStage.COSMIC -> "I turn into stars!"
    }
}
