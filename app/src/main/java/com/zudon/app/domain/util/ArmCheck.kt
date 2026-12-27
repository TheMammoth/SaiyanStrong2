package com.zudon.app.domain.util

import com.zudon.app.domain.model.BodyProfile
import kotlin.math.abs

/** Shoulder height minus knuckle height is the arm, and so are upper arm, forearm and hand. A note, never a stop. */
object ArmCheck {
    val FIELDS = setOf(BodyField.KNUCKLE_HEIGHT, BodyField.SHOULDER_HEIGHT, BodyField.UPPER_ARM, BodyField.FOREARM)
    private const val MAX_DIFFERENCE_CM = 8.0
    private const val NOTE = "These numbers don't fit together. Check shoulder height, knuckle height, upper arm and forearm."

    /** Null when they fit, or when one of them is missing. */
    fun noteFor(values: Map<BodyField, Double>): String? {
        val height = values[BodyField.HEIGHT] ?: return null
        val knuckle = values[BodyField.KNUCKLE_HEIGHT] ?: return null
        val shoulder = values[BodyField.SHOULDER_HEIGHT] ?: return null
        val upperArm = values[BodyField.UPPER_ARM] ?: return null
        val forearm = values[BodyField.FOREARM] ?: return null
        val difference = (shoulder - knuckle) - (upperArm + forearm + BodyLengths.GRIP * height)
        return NOTE.takeIf { abs(difference) > MAX_DIFFERENCE_CM }
    }

    fun noteFor(profile: BodyProfile): String? = noteFor(
        listOfNotNull(
            BodyField.HEIGHT to profile.heightCm,
            profile.knuckleHeightCm?.let { BodyField.KNUCKLE_HEIGHT to it }, profile.shoulderHeightCm?.let { BodyField.SHOULDER_HEIGHT to it },
            profile.upperArmCm?.let { BodyField.UPPER_ARM to it }, profile.forearmCm?.let { BodyField.FOREARM to it }
        ).toMap()
    )
}
