package com.saiyanstrong.util

import org.junit.Assert.assertEquals
import org.junit.Test

class PowerFormatterTest {
    @Test
    fun `one horsepower is 735,5 watts`() {
        assertEquals("1.00 hp", PowerFormatter.format(735.5))
        assertEquals("0.90 hp", PowerFormatter.format(662.0))
        assertEquals("0.90 hp est.", PowerFormatter.format(662.0, estimated = true))
    }

    @Test
    fun `one decimal from ten horsepower`() {
        assertEquals("9.99 hp", PowerFormatter.format(9.99 * 735.5))
        assertEquals("10.0 hp", PowerFormatter.format(9.999 * 735.5))
    }

    @Test
    fun `watts are whole numbers`() {
        assertEquals("662 W", PowerFormatter.formatWatts(662.4))
        assertEquals("1.31 hp · 962 W", PowerFormatter.formatBoth(962.0))
    }
}
