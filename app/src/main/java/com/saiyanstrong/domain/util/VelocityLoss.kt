package com.saiyanstrong.domain.util

import kotlin.math.abs

/** Default target speed loss per set, percent. */
const val DEFAULT_VELOCITY_LOSS_TARGET_PCT = 20

/** A set counts as "same weight" as another within this many kg. */
const val SAME_WEIGHT_TOLERANCE_KG = 2.5

object VelocityLoss {
    /**
     * (best rep mean velocity − last rep mean velocity) / best, for sets with 2+ reps (0..1).
     * Null for one rep or no positive speed; 0 when the last rep is the best.
     */
    fun of(meanVelocities: List<Double>): Double? {
        if (meanVelocities.size < 2) return null
        val best = meanVelocities.max()
        if (best <= 0.0) return null
        return ((best - meanVelocities.last()) / best).coerceAtLeast(0.0)
    }

    /** The last rep fell below best × (1 − target). */
    fun passedTarget(loss: Double?, targetPct: Int): Boolean = loss != null && loss * 100 > targetPct

    fun sameWeight(aKg: Double, bKg: Double): Boolean = abs(aKg - bKg) <= SAME_WEIGHT_TOLERANCE_KG + 1e-9
}
