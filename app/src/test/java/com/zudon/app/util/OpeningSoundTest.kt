package com.zudon.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class OpeningSoundTest {
    /** 1,000 samples a second, so one sample = 1 ms. */
    private fun sound(count: Int, value: (Int) -> Int): WavSound {
        val bytes = ByteArray(count * 2)
        repeat(count) { bytes[it * 2] = value(it).toByte(); bytes[it * 2 + 1] = (value(it) shr 8).toByte() }
        return WavSound(bytes, 0, bytes.size, 1_000)
    }
    private fun WavSound.at(index: Int) = (file[index * 2].toInt() and 0xFF) or (file[index * 2 + 1].toInt() shl 8)

    @Test
    fun `the drop starts exactly at its time, on top of the pages`() {
        val mix = mixOpening(sound(100) { 10 }, null, sound(50) { -300 }, dropAtSec = 0.08f)
        assertEquals(130, mix.size / 2)
        assertEquals(listOf(10, -290, -290, -300, -300), listOf(79, 80, 99, 100, 129).map { mix.at(it) })
    }

    @Test
    fun `the cut part is gone and the rest comes earlier`() {
        val mix = mixOpening(sound(100) { it }, 0.03f to 0.06f, sound(10) { 0 }, dropAtSec = 0.06f)
        assertEquals(70, mix.size / 2)
        assertEquals(listOf(20, 0, 70, 99), listOf(20, 30, 40, 69).map { mix.at(it) })
    }

    @Test
    fun `too loud is cut off, not turned around`() {
        val mix = mixOpening(sound(10) { 30_000 }, null, sound(10) { 30_000 }, dropAtSec = 0f)
        assertEquals(Short.MAX_VALUE.toInt(), mix.at(5))
    }
}
