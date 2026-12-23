package com.saiyanstrong.util.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackGapsTest {

    @Test
    fun `fillGaps interpolates an interior gap linearly`() {
        val f = fillGaps(listOf(0.0 to 0.0, null, null, 3.0 to 30.0))
        assertEquals(4, f.size)
        assertEquals(1.0, f[1].first, 1e-9); assertEquals(10.0, f[1].second, 1e-9)
        assertEquals(2.0, f[2].first, 1e-9); assertEquals(20.0, f[2].second, 1e-9)
    }

    @Test
    fun `fillGaps clamps leading and trailing nulls to the nearest detection`() {
        val f = fillGaps(listOf(null, 5.0 to 5.0, null))
        assertEquals(5.0 to 5.0, f[0])
        assertEquals(5.0 to 5.0, f[2])
    }

    @Test
    fun `fillGaps on an all-null list returns empty`() {
        assertTrue(fillGaps(listOf(null, null, null)).isEmpty())
    }
}
