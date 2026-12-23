package com.saiyanstrong.domain.util

/** The measurement steps of the body-measurement setup, in order. */
enum class BodyField(val label: String, val unit: String, val min: Double, val max: Double, val required: Boolean) {
    HEIGHT("Height", "cm", 120.0, 230.0, required = true),
    BODYWEIGHT("Bodyweight", "kg", 30.0, 250.0, required = true),
    KNEE_HEIGHT("Knee height", "cm", 35.0, 70.0, required = false),
    HIP_HEIGHT("Hip height", "cm", 65.0, 125.0, required = false),
    /** Only asked when the hip height is filled in. */
    SQUAT_HIP("Squat depth", "cm", 15.0, 85.0, required = false),
    /** Only asked when the hip height is filled in. */
    KNEE_TRAVEL("Knee travel", "cm", 3.0, 35.0, required = false),
    KNUCKLE_HEIGHT("Knuckle height", "cm", 50.0, 110.0, required = false),
    SHOULDER_HEIGHT("Shoulder height", "cm", 100.0, 200.0, required = false),
    UPPER_ARM("Upper arm", "cm", 20.0, 50.0, required = false),
    FOREARM("Forearm", "cm", 18.0, 40.0, required = false),
    CALF_RANGE("Calf range", "cm", 3.0, 20.0, required = false),
    /** Only asked when the calf range is skipped. */
    FOOT_LEVER("Foot lever", "cm", 10.0, 25.0, required = false),
    CURL_RANGE("Curl range", "cm", 25.0, 85.0, required = false)
}

/** Range and cross-checks for body measurements. Returns a plain error message, or null when fine. */
object BodyMeasurementValidator {

    /** The shoulder point sits at about 82% of height; outside this share it's a measuring mistake. */
    private const val SHOULDER_MIN_SHARE = 0.76
    private const val SHOULDER_MAX_SHARE = 0.88
    private const val MIN_THIGH_CM = 20.0
    private const val MIN_SQUAT_DROP_CM = 20.0
    private const val MIN_TORSO_CM = 25.0
    const val MAX_KNEE_TRAVEL_SHARE = 0.7

    /** Accepts "." or "," as the decimal mark; null when the text is not a number. */
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    /**
     * [values] holds the numbers entered so far (other fields), for the cross-checks
     * knuckle height < shoulder height < height, and knee < hip < shoulder.
     */
    fun validate(field: BodyField, text: String, values: Map<BodyField, Double>): String? {
        if (text.isBlank()) return if (field.required) "Enter your ${field.label.lowercase()}." else null
        val value = parse(text) ?: return "Enter a number, like 82.5."
        if (value < field.min || value > field.max) {
            return "${field.label} should be between ${fmt(field.min)} and ${fmt(field.max)} ${field.unit}."
        }
        val height = values[BodyField.HEIGHT]
        val shoulder = values[BodyField.SHOULDER_HEIGHT]
        val knuckle = values[BodyField.KNUCKLE_HEIGHT]
        val knee = values[BodyField.KNEE_HEIGHT]
        val hip = values[BodyField.HIP_HEIGHT]
        return when (field) {
            BodyField.HIP_HEIGHT -> when {
                knee != null && value - knee < MIN_THIGH_CM -> "Hip height should be at least ${fmt(MIN_THIGH_CM)} cm above your knee height."
                else -> null
            }
            BodyField.SQUAT_HIP -> when {
                hip != null && hip - value < MIN_SQUAT_DROP_CM ->
                    "This is your hip height at the bottom, so it should be at least ${fmt(MIN_SQUAT_DROP_CM)} cm below your standing hip height."
                else -> null
            }
            BodyField.KNEE_TRAVEL -> when {
                knee != null && value > knee * MAX_KNEE_TRAVEL_SHARE ->
                    "That's too far for your knee height. Measure from the ankle bone to the knee joint, straight along the floor."
                else -> null
            }
            BodyField.KNUCKLE_HEIGHT -> when {
                shoulder != null && value >= shoulder -> "Knuckle height should be lower than your shoulder height."
                height != null && value >= height -> "Knuckle height should be lower than your height."
                else -> null
            }
            BodyField.SHOULDER_HEIGHT -> when {
                height != null && value >= height -> "Shoulder height should be lower than your height."
                knuckle != null && value <= knuckle -> "Shoulder height should be higher than your knuckle height."
                height != null && (value < height * SHOULDER_MIN_SHARE || value > height * SHOULDER_MAX_SHARE) ->
                    "At your height, the shoulder point is usually between ${(height * SHOULDER_MIN_SHARE).toInt()} and " +
                        "${(height * SHOULDER_MAX_SHARE).toInt()} cm. Measure from the floor to the bony point on top."
                hip != null && value - hip < MIN_TORSO_CM -> "Shoulder height should be at least ${fmt(MIN_TORSO_CM)} cm above your hip height."
                else -> null
            }
            BodyField.HEIGHT -> when {
                shoulder != null && value <= shoulder -> "Height should be more than your shoulder height."
                else -> null
            }
            else -> null
        }
    }

    private fun fmt(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
}
