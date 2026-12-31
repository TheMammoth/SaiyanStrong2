package com.zudon.app.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class ZeroLagButterworthTest {

    private fun wave(rate: Double, hz: Double, seconds: Double) = DoubleArray((rate * seconds).toInt()) { sin(2 * PI * hz * it / rate) }

    /** How much of a wave is left in the middle of the result (0..1). */
    private fun share(rate: Double, cutoff: Double, hz: Double): Double {
        val before = wave(rate, hz, 20.0)
        val after = ZeroLagButterworth(rate, cutoff).filter(before)
        val middle = before.size / 4 until before.size * 3 / 4
        return sqrt(middle.sumOf { after[it] * after[it] } / middle.sumOf { before[it] * before[it] })
    }

    @Test
    fun `the cutoff counts for both passes together`() {
        for (rate in listOf(30.0, 60.0)) for (cutoff in listOf(4.0, 5.0, 6.0)) {
            assertEquals("$cutoff Hz at $rate", 1 / sqrt(2.0), share(rate, cutoff, cutoff), 0.01)
            assertTrue(share(rate, cutoff, 0.5) > 0.995)
            // Two passes: 1 / (1 + (√2 − 1) · 2⁴) = 0.13, a little less close to half the frame rate.
            assertTrue(share(rate, cutoff, 2 * cutoff) < 0.14)
        }
    }

    @Test
    fun `nothing is shifted in time`() {
        val before = wave(60.0, 1.0, 5.0)
        val after = ZeroLagButterworth(60.0, 6.0).filter(before)
        for (i in 60 until 240) assertEquals(before[i], after[i], 0.01)
    }

    @Test
    fun `still and steadily moving stay the same up to both ends`() {
        val filter = ZeroLagButterworth(30.0, 6.0)
        filter.filter(DoubleArray(40) { 0.7 }).forEach { assertEquals(0.7, it, 1e-9) }
        filter.filter(DoubleArray(40) { 0.02 * it }).forEachIndexed { i, value -> assertEquals(0.02 * i, value, 1e-5) }
    }

    @Test
    fun `very few values`() {
        val filter = ZeroLagButterworth(30.0, 6.0)
        assertEquals(0, filter.filter(DoubleArray(0)).size)
        assertEquals(3.0, filter.filter(doubleArrayOf(3.0)).single(), 0.0)
        val three = filter.filter(doubleArrayOf(0.0, 0.1, 0.2))
        assertEquals(3, three.size)
        three.forEachIndexed { i, value -> assertTrue(abs(value - 0.1 * i) < 0.02) }
    }

    @Test
    fun `the cutoff stays below 40 percent of the frame rate`() {
        assertTrue(ZeroLagButterworth.isPossible(30.0, 10.0))
        assertFalse(ZeroLagButterworth.isPossible(24.0, 10.0))
        assertFalse(ZeroLagButterworth.isPossible(15.0, 6.0))
    }
}
