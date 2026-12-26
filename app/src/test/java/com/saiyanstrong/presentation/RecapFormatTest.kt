package com.saiyanstrong.presentation

import com.saiyanstrong.presentation.screens.recaps.changeLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class RecapFormatTest {
    @Test
    fun `the change of a best is a whole number with its sign`() {
        assertEquals("+5 kg", changeLabel(4.6))
        assertEquals("−3 kg", changeLabel(-2.8))
    }

    @Test
    fun `a very small change is no change`() {
        assertEquals("±0 kg", changeLabel(0.3))
        assertEquals("±0 kg", changeLabel(-0.3))
    }

    @Test
    fun `a lift without an older best`() = assertEquals("first time", changeLabel(null))
}
