package com.saiyanstrong.domain.util

import kotlin.math.max

/** Horizontal positions (cm, forward = positive) of one moment of a lift, seen from the side. */
data class SideView(
    val kneeX: Double,
    val hipX: Double,
    val shoulderX: Double,
    val headX: Double,
    val barX: Double
)

/** Turning force (Nm) at each joint, both sides of the body together. Negative = the weight helps the joint straighten. */
data class JointDemand(val hipNm: Double, val kneeNm: Double, val backNm: Double) {
    /** Hips' part of hips + knees, 0..1. The lower back overlaps with the hips, so it isn't in the split. */
    val hipShare: Double
        get() {
            val hip = max(hipNm, 0.0)
            val total = hip + max(kneeNm, 0.0)
            return if (total > 0) hip / total else 0.0
        }
}

/**
 * Estimated joint demand: every weight above a joint times how far in front of or behind it that weight sits.
 * Slow lifting, side view. Body-part weights are population averages (de Leva 1996) as shares of bodyweight.
 */
object JointDemandCalculator {
    private const val G = 9.81
    private const val HEAD = 0.069
    private const val TRUNK = 0.435
    private const val ARMS = 0.099
    private const val THIGHS = 0.283
    /** The trunk above the lowest back joint. */
    private const val UPPER_TRUNK = 0.323
    // Where each part's weight sits: along hip to shoulder, and along hip to knee.
    private const val TRUNK_CENTRE = 0.52
    private const val UPPER_TRUNK_CENTRE = 0.66
    private const val THIGH_CENTRE = 0.41
    /** The lowest back joint, along hip to shoulder. */
    private const val BACK_JOINT = 0.12

    fun demandNm(massKg: Double, horizontalOffsetCm: Double): Double = massKg * G * horizontalOffsetCm / 100.0

    fun at(side: SideView, loadKg: Double, bodyweightKg: Double): JointDemand {
        fun alongTorso(share: Double) = side.hipX + (side.shoulderX - side.hipX) * share
        val armsX = (side.shoulderX + side.barX) / 2
        val backX = alongTorso(BACK_JOINT)
        val thighX = side.hipX + (side.kneeX - side.hipX) * THIGH_CENTRE

        /** Bar, head and arms: above all three joints. [jointX] sits behind them when positive. */
        fun shared(jointX: Double) = demandNm(loadKg, side.barX - jointX) +
            demandNm(HEAD * bodyweightKg, side.headX - jointX) + demandNm(ARMS * bodyweightKg, armsX - jointX)

        val trunkX = alongTorso(TRUNK_CENTRE)
        return JointDemand(
            hipNm = shared(side.hipX) + demandNm(TRUNK * bodyweightKg, trunkX - side.hipX),
            // The knee works against weight behind it, the hip and back against weight in front.
            kneeNm = -(shared(side.kneeX) + demandNm(TRUNK * bodyweightKg, trunkX - side.kneeX) +
                demandNm(THIGHS * bodyweightKg, thighX - side.kneeX)),
            backNm = shared(backX) + demandNm(UPPER_TRUNK * bodyweightKg, alongTorso(UPPER_TRUNK_CENTRE) - backX)
        )
    }

    /** The hardest point of the lift: where hips and knees together work most. Null when [motion] has no side view. */
    fun hardest(motion: BodyMotion, loadKg: Double, bodyweightKg: Double): JointDemand? {
        val sideAt = motion.sideAt ?: return null
        return (0..50).map { at(sideAt(it / 100f), loadKg, bodyweightKg) }.maxByOrNull { max(it.hipNm, 0.0) + max(it.kneeNm, 0.0) }
    }
}
