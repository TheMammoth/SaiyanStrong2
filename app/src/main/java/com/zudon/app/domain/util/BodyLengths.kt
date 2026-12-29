package com.zudon.app.domain.util

import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.LiftStyle

/**
 * The lengths (cm) the "Me" stickman is drawn with. Missing or impossible measurements are replaced by
 * average shares of body height, and named in [estimated] so the screen can say so.
 */
data class BodyLengths(
    val heightCm: Double,
    /** Floor to the ankle joint. Never measured, too small to matter. */
    val ankleCm: Double,
    val kneeCm: Double,
    val hipCm: Double,
    val shoulderCm: Double,
    /** Shoulder to the bar in the hand, arm straight. */
    val armCm: Double,
    val upperArmCm: Double,
    /** Elbow to wrist. Only for the drawings. */
    val forearmCm: Double,
    /** Floor to the hip point at the bottom of the squat; null = thighs level. */
    val squatHipCm: Double?,
    val estimated: List<String>,
    /** Bottom of the squat: knee joint in front of the ankle; null = not measured. */
    val kneeTravelCm: Double? = null,
    /** Bottom of the squat: the part of the thigh that can't be seen from the side, because the knees go out. */
    val stanceShortening: Double = 0.0,
    /** Length of the foot, 1 = average. The bar stays over its middle. */
    val footShare: Double = 1.0,
    /** Half the width between the shoulders and between the hips, as shares of the height. Only for the presses. */
    val shoulderHalf: Double = SHOULDER_HALF,
    val hipHalf: Double = HIP_HALF,
    /** The upper arm is an average one, which [estimated] doesn't say when the whole arm is known. */
    val isUpperArmEstimated: Boolean = false
) {
    val shinCm get() = kneeCm - ankleCm
    val thighCm get() = hipCm - kneeCm
    val torsoCm get() = shoulderCm - hipCm
    /** Length of the forearm in the squat drawing, 1 = average. */
    val forearmShare get() = Limb.FOREARM.drawn(forearmCm / heightCm)

    /** The same body with [style]'s own squat depth and knee travel, where it has them. */
    fun withSquatOf(style: LiftStyle?): BodyLengths = copy(
        squatHipCm = style?.squatHipCm?.takeIf { it < hipCm } ?: squatHipCm,
        kneeTravelCm = style?.kneeTravelCm?.coerceAtMost(maxKneeTravel(kneeCm)) ?: kneeTravelCm
    )

    companion object {
        private fun maxKneeTravel(kneeCm: Double) = kneeCm * BodyMeasurementValidator.MAX_KNEE_TRAVEL_SHARE

        // Average segment heights as shares of standing height (Drillis and Contini).
        internal const val ANKLE = 0.039
        private const val KNEE = 0.285
        private const val HIP = 0.530
        private const val SHOULDER = 0.818
        internal const val UPPER_ARM = 0.186
        internal const val FOREARM = 0.146
        /** Wrist to the bar in a closed hand. */
        internal const val GRIP = 0.05
        internal const val SHOULDER_HALF = 0.09
        internal const val HIP_HALF = 0.07

        fun from(profile: BodyProfile): BodyLengths {
            val h = profile.heightCm
            val estimated = mutableListOf<String>()
            fun pick(value: Double?, share: Double, tolerance: Double, name: String): Double =
                value?.takeIf { it in h * (share - tolerance)..h * (share + tolerance) } ?: (h * share).also { estimated += name }

            val knee = pick(profile.kneeHeightCm, KNEE, 0.06, "knee height")
            val hip = pick(profile.hipHeightCm, HIP, 0.07, "hip height")
            val shoulder = pick(profile.shoulderHeightCm, SHOULDER, 0.06, "shoulder height")
            val hanging = profile.knuckleHeightCm?.let { shoulder - it }
                ?.takeIf { it in h * 0.30..h * 0.48 }
            // The upper arm alone only places the elbow, so it isn't listed when the whole arm is known.
            val upperArm = pick(profile.upperArmCm, UPPER_ARM, 0.05, "upper arm")
            val isUpperArmEstimated = "upper arm" in estimated
            if (hanging != null) estimated -= "upper arm"
            val forearm = profile.forearmCm?.takeIf { it in h * (FOREARM - 0.05)..h * (FOREARM + 0.05) }
                ?: hanging?.let { it - upperArm - GRIP * h } ?: (FOREARM * h)
            val arm = hanging ?: (upperArm + pick(profile.forearmCm, FOREARM, 0.05, "forearm") + GRIP * h)
            return BodyLengths(
                heightCm = h, ankleCm = ANKLE * h, kneeCm = knee, hipCm = hip, shoulderCm = shoulder,
                armCm = arm, upperArmCm = upperArm, forearmCm = forearm,
                squatHipCm = profile.squatHipCm?.takeIf { it > 0.1 * h && it < hip }, estimated = estimated,
                kneeTravelCm = profile.kneeTravelCm?.coerceAtMost(maxKneeTravel(knee)),
                isUpperArmEstimated = isUpperArmEstimated
            )
        }
    }
}
