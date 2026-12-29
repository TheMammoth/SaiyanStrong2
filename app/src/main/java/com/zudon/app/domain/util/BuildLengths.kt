package com.zudon.app.domain.util

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios
import kotlin.math.sqrt

/** The body types as lengths for [BodyStickmanBuilder], as shares of body height. Change a type here. */
object BuildLengths {
    /** Without a measured height. */
    const val DEFAULT_HEIGHT_CM = 180.0

    // This half hip width is a normal stance; with that one the thigh looks this much shorter from the side at the bottom of
    // the squat, because the knees go out.
    private const val NORMAL_HIP = BodyLengths.HIP_HALF
    private const val WIDE_HIP = 0.105
    private const val WIDE_STANCE = 0.20
    /** Between the legs and the hands in the deadlift. */
    private const val HANDS_CLEAR_CM = 12.0

    /** [shoulder] and [hip] are half the width. */
    private class Build(
        val shin: Double, val thigh: Double, val back: Double, val upperArm: Double = BodyLengths.UPPER_ARM, val forearm: Double = BodyLengths.FOREARM,
        val shoulder: Double = BodyLengths.SHOULDER_HALF, val hip: Double = NORMAL_HIP, val foot: Double = 1.0
    )

    private val LongFemur = Build(shin = 0.24, thigh = 0.26, back = 0.26, upperArm = 0.197, forearm = 0.155)
    private val ShortFemur = Build(shin = 0.30, thigh = 0.20, back = 0.32, upperArm = 0.175, forearm = 0.137)
    private val Proportional = Build(shin = 0.27, thigh = 0.23, back = 0.29)
    private val WideHip = Build(shin = 0.27, thigh = 0.23, back = 0.29, hip = WIDE_HIP)

    /** [custom] = the own proportions, for [Archetype.CUSTOM]. */
    fun of(type: Archetype, heightCm: Double, custom: LimbRatios): BodyLengths = lengths(
        heightCm,
        when (type) {
            Archetype.LONG_FEMUR -> LongFemur
            Archetype.SHORT_FEMUR -> ShortFemur
            Archetype.PROPORTIONAL -> Proportional
            Archetype.WIDE_HIP -> WideHip
            Archetype.CUSTOM -> own(custom)
            Archetype.ME -> error("Me is drawn from the measurements")
        }
    )

    fun proportional(heightCm: Double): BodyLengths = lengths(heightCm, Proportional)

    fun custom(ratios: LimbRatios, heightCm: Double): BodyLengths = lengths(heightCm, own(ratios))

    private fun own(ratios: LimbRatios) = Build(
        shin = ratios.shankRatio.toDouble(), thigh = ratios.thighRatio.toDouble(), back = ratios.torsoRatio.toDouble(),
        upperArm = ratios.upperArmRatio.toDouble(), forearm = ratios.forearmRatio.toDouble(),
        shoulder = ratios.shoulderHalfRatio.toDouble(), hip = ratios.hipHalfRatio.toDouble(),
        foot = (ratios.footLenRatio / Limb.FOOT.balanced).toDouble()
    )

    /** The sliders for [body], for "Change these lengths". What nobody can change stays as in [others]. */
    fun ratiosOf(body: BodyLengths, others: LimbRatios): LimbRatios = others.copy(
        thighRatio = (body.thighCm / body.heightCm).toFloat(), shankRatio = (body.shinCm / body.heightCm).toFloat(),
        torsoRatio = (body.torsoCm / body.heightCm).toFloat(), upperArmRatio = (body.upperArmCm / body.heightCm).toFloat(),
        forearmRatio = (body.forearmCm / body.heightCm).toFloat(), shoulderHalfRatio = body.shoulderHalf.toFloat(),
        hipHalfRatio = body.hipHalf.toFloat(), footLenRatio = (body.footShare * Limb.FOOT.balanced).toFloat()
    ).inSliderRange()

    /**
     * Shoulder to bar in the deadlift, seen from the side. Hips wider than the shoulders make the grip wider, and that costs reach:
     * only the difference to the balanced man counts, whose arm is as long as before.
     */
    private fun reachCm(heightCm: Double, build: Build): Double {
        fun straight(arm: Double, hip: Double, shoulder: Double): Double {
            val aside = (hip * heightCm + HANDS_CLEAR_CM - shoulder * heightCm).coerceAtLeast(0.0)
            return sqrt(arm * arm - aside * aside)
        }
        val arm = (build.upperArm + build.forearm + BodyLengths.GRIP) * heightCm
        val balanced = (BodyLengths.UPPER_ARM + BodyLengths.FOREARM + BodyLengths.GRIP) * heightCm
        return straight(arm, build.hip, build.shoulder) + balanced - straight(balanced, NORMAL_HIP, BodyLengths.SHOULDER_HALF)
    }

    private fun lengths(heightCm: Double, build: Build): BodyLengths {
        val ankle = BodyLengths.ANKLE * heightCm
        val knee = ankle + build.shin * heightCm
        val hip = knee + build.thigh * heightCm
        return BodyLengths(
            heightCm = heightCm, ankleCm = ankle, kneeCm = knee, hipCm = hip, shoulderCm = hip + build.back * heightCm,
            armCm = reachCm(heightCm, build), upperArmCm = build.upperArm * heightCm, forearmCm = build.forearm * heightCm,
            squatHipCm = null, estimated = emptyList(),
            stanceShortening = (WIDE_STANCE * (build.hip - NORMAL_HIP) / (WIDE_HIP - NORMAL_HIP)).coerceIn(0.0, WIDE_STANCE),
            footShare = build.foot, shoulderHalf = build.shoulder, hipHalf = build.hip
        )
    }
}

/** A body type doing [lift], with the same calculation as "Me". [figure] = the man of a press. */
fun buildMotion(lengths: BodyLengths, lift: LiftType, figure: PressFigure? = null): BodyMotion =
    if (lift.isDrawnFromTheSide) BodyStickmanBuilder.build(lengths, lift, romCm = null, stopsEarly = true) else pressMotion(lengths, lift, figure)
