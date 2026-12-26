package com.zudon.app.domain.util

import com.zudon.app.domain.model.ZudonStage

/** A new stage the user hasn't seen yet: the drawing before and the one now. */
data class StageStep(val from: ZudonStage, val to: ZudonStage)

/** The step to show, or null. [lastShown] null = the app didn't remember stages before, so there's nothing to show. */
fun stageStep(lastShown: ZudonStage?, current: ZudonStage): StageStep? =
    lastShown?.takeIf { current > it }?.let { StageStep(it, current) }

/** Null at the last stage. */
fun nextStage(power: Int): ZudonStage? = ZudonStage.entries.firstOrNull { it.threshold > power }

/** What the hero on Home says: the power left to the next drawing style. */
fun powerBubble(power: Int): String {
    val next = nextStage(power) ?: return "I'm finished. You're not!"
    val left = "%,d".format(next.threshold - power)
    return when (next) {
        ZudonStage.SKETCH, ZudonStage.INK -> "$left more and I get inked!"
        ZudonStage.TONE -> "$left more and I get my dots!"
        ZudonStage.IMPACT -> "$left more and I get speed lines!"
        ZudonStage.RED_PRINT -> "$left more and I turn red!"
        ZudonStage.FULL_COLOUR -> "$left more and I get full colour!"
    }
}
