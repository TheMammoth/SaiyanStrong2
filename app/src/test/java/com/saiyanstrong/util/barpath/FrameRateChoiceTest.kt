package com.saiyanstrong.util.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameRateChoiceTest {
    @Test
    fun `60 fps with room to slow down is best`() =
        assertEquals(30 to 60, chooseFrameRate(listOf(15 to 30, 30 to 30, 60 to 60, 30 to 60)))

    @Test
    fun `fixed 60 is used when it is the only 60`() =
        assertEquals(60 to 60, chooseFrameRate(listOf(15 to 30, 30 to 30, 60 to 60)))

    @Test
    fun `no 60 means a steady 30, and slow motion is never picked`() =
        assertEquals(30 to 30, chooseFrameRate(listOf(15 to 30, 30 to 30, 120 to 120)))

    @Test
    fun `nothing usable leaves it to the phone`() {
        assertNull(chooseFrameRate(emptyList()))
        assertNull(chooseFrameRate(listOf(15 to 24)))
    }
}
