package com.saiyanstrong.domain.util

// What a cell for kg or reps contains after a key of the app's own number pad. Pure.

private const val MAX_KG_DIGITS = 4
private const val MAX_DECIMALS = 2
private const val MAX_REPS_DIGITS = 3
const val MAX_PAD_KG = 9_999.0
const val MAX_PAD_REPS = 999

enum class PadCellKind { KG, REPS }

sealed interface PadKey {
    data class Digit(val value: Int) : PadKey
    data object Point : PadKey
    /** The last digit, or everything when the number is selected. */
    data object Delete : PadKey
    data object Empty : PadKey
}

/** [isSelected] = the next digit starts a new number. */
data class PadNumber(val text: String, val isSelected: Boolean = false) {

    /** The same number when the key does nothing here. */
    fun press(key: PadKey, kind: PadCellKind): PadNumber = when (key) {
        is PadKey.Digit -> digit(key.value, kind)
        PadKey.Point -> when {
            kind == PadCellKind.REPS -> this
            startsNew -> PadNumber("0.")
            hasPoint -> this
            else -> PadNumber("$text.")
        }
        PadKey.Delete -> if (text.isEmpty()) this else PadNumber(if (isSelected) "" else text.dropLast(1))
        PadKey.Empty -> if (text.isEmpty()) this else PadNumber("")
    }

    private val startsNew get() = isSelected || text.isEmpty()

    /** Some phones write 102,5. */
    private val hasPoint get() = '.' in text || ',' in text

    private fun digit(value: Int, kind: PadCellKind): PadNumber = when {
        startsNew || text == "0" -> if (kind == PadCellKind.REPS && value == 0) this else PadNumber("$value")
        hasPoint -> if (text.substringAfterLast('.').substringAfterLast(',').length < MAX_DECIMALS) PadNumber("$text$value") else this
        text.length < (if (kind == PadCellKind.KG) MAX_KG_DIGITS else MAX_REPS_DIGITS) -> PadNumber("$text$value")
        else -> this
    }
}

/** One step from [fromKg]: never under 0, and at the top it stays where it is. */
fun steppedKg(fromKg: Double, direction: Int, stepKg: Double): Double =
    (fromKg + direction * stepKg).coerceAtLeast(0.0).let { if (direction > 0 && it > MAX_PAD_KG) fromKg else it }

fun steppedReps(from: Int, direction: Int): Int = (from + direction).coerceIn(1, maxOf(MAX_PAD_REPS, from))

/** What a cell shows after it was left: "102." is 102, and an empty one shows the number it counts as again. */
fun leftCellText(text: String, countsAs: String): String = text.trimEnd('.', ',').ifEmpty { countsAs }
