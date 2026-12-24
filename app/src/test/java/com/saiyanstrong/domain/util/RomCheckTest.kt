package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RomCheckTest {
    @Test
    fun `a wrong plate is noticed in both directions`() {
        assertEquals(RomWarning(90.0, 58.0), RomCheck.check(listOf(90.0), 58.0))
        assertEquals(RomWarning(38.0, 58.0), RomCheck.check(listOf(38.0), 58.0))
        assertNull(RomCheck.check(listOf(70.0), 58.0))
    }

    @Test
    fun `one short rep does not count, and nothing known means no message`() {
        assertNull(RomCheck.check(listOf(57.0, 30.0, 58.0), 58.0))
        assertNull(RomCheck.check(listOf(90.0), null))
        assertNull(RomCheck.check(emptyList(), 58.0))
    }

    @Test
    fun `tape beats body beats videos`() {
        val videos = listOf(50.0, 60.0, 55.0)
        assertEquals(58.0, RomCheck.usualRomCm(58.0, 56.0, videos)!!, 0.0)
        assertEquals(56.0, RomCheck.usualRomCm(null, 56.0, videos)!!, 0.0)
        assertEquals(55.0, RomCheck.usualRomCm(null, null, videos)!!, 0.0)
        assertNull(RomCheck.usualRomCm(null, null, videos.take(2)))
    }
}
