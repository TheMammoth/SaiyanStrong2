package com.saiyanstrong.domain

import com.saiyanstrong.domain.util.TapeRomCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TapeRomCalculatorTest {
    @Test
    fun `rom is the height difference in either order`() {
        assertEquals(57.0, TapeRomCalculator.romCm("22.5", "79,5")!!, 1e-9)
        assertEquals(60.0, TapeRomCalculator.romCm("150", "90")!!, 1e-9)
    }

    @Test
    fun `rejects text, negatives and impossible distances`() {
        assertNull(TapeRomCalculator.romCm("", "80"))
        assertNull(TapeRomCalculator.romCm("abc", "80"))
        assertNull(TapeRomCalculator.romCm("NaN", "80"))
        assertNull(TapeRomCalculator.romCm("-10", "40"))
        assertNull(TapeRomCalculator.romCm("80", "81"))
        assertNull(TapeRomCalculator.romCm("0", "200"))
    }
}
