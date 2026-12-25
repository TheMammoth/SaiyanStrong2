package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.SaiyanStage

/** A new stage the user hasn't seen yet: the drawing before and the one now. */
data class StageStep(val from: SaiyanStage, val to: SaiyanStage)

/** The step to show, or null. [lastShown] null = the app didn't remember stages before, so there's nothing to show. */
fun stageStep(lastShown: SaiyanStage?, current: SaiyanStage): StageStep? =
    lastShown?.takeIf { current > it }?.let { StageStep(it, current) }

/** Null at the last stage. */
fun nextStage(power: Int): SaiyanStage? = SaiyanStage.entries.firstOrNull { it.threshold > power }

/** What the hero on Home says: the power left to the next drawing style. */
fun powerBubble(power: Int): String {
    val next = nextStage(power) ?: return "I'm finished. You're not!"
    val left = "%,d".format(next.threshold - power)
    return when (next) {
        SaiyanStage.BASE, SaiyanStage.SSJ1 -> "$left more and I get inked!"
        SaiyanStage.SSJ2 -> "$left more and I get my dots!"
        SaiyanStage.SSJ3 -> "$left more and I get speed lines!"
        SaiyanStage.SSJ_GOD -> "$left more and I turn red!"
        SaiyanStage.ULTRA -> "$left more and I get full colour!"
    }
}
