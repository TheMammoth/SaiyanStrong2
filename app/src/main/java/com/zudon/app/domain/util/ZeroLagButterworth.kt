package com.zudon.app.domain.util

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * 2nd-order Butterworth low-pass, run forwards and then backwards, so nothing is shifted in time. [cutoffHz] is the
 * FINAL cutoff: where the two passes together let 71% through. Each pass alone is set higher for that.
 * The values have to be evenly spaced, [sampleRateHz] per second. Pure.
 */
class ZeroLagButterworth(private val sampleRateHz: Double, private val cutoffHz: Double) {
    init {
        require(isPossible(sampleRateHz, cutoffHz)) { "A cutoff of $cutoffHz Hz needs more than $sampleRateHz values per second" }
    }

    private val warped = tan(PI * cutoffHz / sampleRateHz) / TWO_PASS_FACTOR
    private val norm = 1.0 / (1.0 + sqrt(2.0) * warped + warped * warped)
    private val b0 = warped * warped * norm
    private val a1 = 2.0 * (warped * warped - 1.0) * norm
    private val a2 = (1.0 - sqrt(2.0) * warped + warped * warped) * norm

    /**
     * As many values as were given. Both ends are lengthened by turning the values around the end point, and cut off
     * again afterwards, so a bar that is moving there goes on moving and one that stands still goes on standing.
     */
    fun filter(values: DoubleArray): DoubleArray {
        if (values.size < 2) return values.copyOf()
        val padding = min(values.size - 1, (PADDING_PERIODS * sampleRateHz / cutoffHz).roundToInt())
        val first = endPoint(values)
        val last = endPoint(values.reversedArray())
        val padded = DoubleArray(values.size + 2 * padding) { i ->
            val at = i - padding
            when {
                at < 0 -> 2 * first - values[-at]
                at > values.lastIndex -> 2 * last - values[2 * values.lastIndex - at]
                else -> values[at]
            }
        }
        val forwards = onePass(padded)
        val both = onePass(forwards.reversedArray()).reversedArray()
        return both.copyOfRange(padding, padding + values.size)
    }

    /** Starts as if the first value had been there for ever. */
    private fun onePass(values: DoubleArray): DoubleArray {
        var x1 = values.first()
        var x2 = x1
        var y1 = x1
        var y2 = x1
        return DoubleArray(values.size) { i ->
            val x = values[i]
            val y = b0 * (x + 2 * x1 + x2) - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            y
        }
    }

    /** Where a straight line through the first 0.1 s begins: one noisy first value alone would look like speed there. */
    private fun endPoint(values: DoubleArray): Double {
        val count = ((END_POINT_SECONDS * sampleRateHz).roundToInt() + 1).coerceIn(2, values.size)
        val meanX = (count - 1) / 2.0
        val meanY = (0 until count).sumOf { values[it] } / count
        val slope = (0 until count).sumOf { (it - meanX) * (values[it] - meanY) } / (0 until count).sumOf { (it - meanX).pow(2) }
        return meanY - slope * meanX
    }

    companion object {
        /** A cutoff has to stay below this share of the frame rate. */
        const val MAX_SHARE_OF_RATE = 0.4
        private const val PADDING_PERIODS = 2.0
        private const val END_POINT_SECONDS = 0.1

        /** Two equal 2nd-order passes: (√2 − 1)^¼. */
        private val TWO_PASS_FACTOR = (sqrt(2.0) - 1.0).pow(0.25)

        fun isPossible(sampleRateHz: Double, cutoffHz: Double): Boolean =
            cutoffHz > 0.0 && cutoffHz < MAX_SHARE_OF_RATE * sampleRateHz
    }
}
