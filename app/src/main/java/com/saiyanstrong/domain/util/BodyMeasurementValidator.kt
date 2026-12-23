package com.saiyanstrong.domain.util

/** The measurement steps of the body-measurement setup, in order. */
enum class BodyField(val label: String, val unit: String, val min: Double, val max: Double, val required: Boolean) {
    HEIGHT("Height", "cm", 120.0, 230.0, required = true),
    BODYWEIGHT("Bodyweight", "kg", 30.0, 250.0, required = true),
    KNUCKLE_HEIGHT("Knuckle height", "cm", 50.0, 110.0, required = false),
    SHOULDER_HEIGHT("Shoulder height", "cm", 100.0, 200.0, required = false),
    UPPER_ARM("Upper arm", "cm", 20.0, 50.0, required = false),
    FOREARM("Forearm", "cm", 18.0, 40.0, required = false),
    FOOT_LEVER("Foot lever", "cm", 10.0, 25.0, required = false)
}

/** Range and cross-checks for body measurements. Returns a plain error message, or null when fine. */
object BodyMeasurementValidator {

    /** Accepts "." or "," as the decimal mark; null when the text is not a number. */
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    /**
     * [values] holds the numbers entered so far (other fields), for the cross-checks
     * knuckle height < shoulder height < height.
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
        return when (field) {
            BodyField.KNUCKLE_HEIGHT -> when {
                shoulder != null && value >= shoulder -> "Knuckle height should be lower than your shoulder height."
                height != null && value >= height -> "Knuckle height should be lower than your height."
                else -> null
            }
            BodyField.SHOULDER_HEIGHT -> when {
                height != null && value >= height -> "Shoulder height should be lower than your height."
                knuckle != null && value <= knuckle -> "Shoulder height should be higher than your knuckle height."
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
