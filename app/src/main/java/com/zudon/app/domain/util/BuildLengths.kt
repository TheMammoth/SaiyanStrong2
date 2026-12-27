package com.zudon.app.domain.util

import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.LimbRatios

/** The body types as lengths for [BodyStickmanBuilder], as shares of body height. Change a type here. */
object BuildLengths {
    /** Without a measured height. */
    const val DEFAULT_HEIGHT_CM = 180.0

    /** [stance] = how much shorter the thigh looks from the side at the bottom of the squat, because the knees go out. */
    private class Build(val shin: Double, val thigh: Double, val back: Double, val stance: Double = 0.0, val foot: Double = 1.0)

    private val LongFemur = Build(shin = 0.24, thigh = 0.26, back = 0.26)
    private val ShortFemur = Build(shin = 0.30, thigh = 0.20, back = 0.32)
    private val Proportional = Build(shin = 0.27, thigh = 0.23, back = 0.29)
    private const val WIDE_STANCE = 0.20
    private val WideHip = Build(shin = 0.27, thigh = 0.23, back = 0.29, stance = WIDE_STANCE)

    // The own proportions: this hip width is a normal stance, that one the stance of Wide Hip.
    private const val NORMAL_HIP = 0.070
    private const val WIDE_HIP = 0.105
    private const val NORMAL_FOOT = 0.10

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
        stance = (WIDE_STANCE * (ratios.hipHalfRatio - NORMAL_HIP) / (WIDE_HIP - NORMAL_HIP)).coerceIn(0.0, WIDE_STANCE),
        foot = ratios.footLenRatio / NORMAL_FOOT
    )

    private fun lengths(heightCm: Double, build: Build): BodyLengths {
        val ankle = BodyLengths.ANKLE * heightCm
        val knee = ankle + build.shin * heightCm
        val hip = knee + build.thigh * heightCm
        return BodyLengths(
            heightCm = heightCm, ankleCm = ankle, kneeCm = knee, hipCm = hip, shoulderCm = hip + build.back * heightCm,
            armCm = (BodyLengths.UPPER_ARM + BodyLengths.FOREARM + BodyLengths.GRIP) * heightCm, upperArmCm = BodyLengths.UPPER_ARM * heightCm,
            squatHipCm = null, estimated = emptyList(), stanceShortening = build.stance, footShare = build.foot
        )
    }
}

/** A body type doing [lift], with the same calculation as "Me". */
fun buildMotion(lengths: BodyLengths, lift: LiftType): BodyMotion = BodyStickmanBuilder.build(lengths, lift, romCm = null, stopsEarly = true)
