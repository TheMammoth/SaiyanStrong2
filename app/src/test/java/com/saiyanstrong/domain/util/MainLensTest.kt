package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainLensTest {
    private val main = BackLens("0", focalMm = 5.4, sensorWidthMm = 7.3) // 27 mm
    private val ultraWide = BackLens("2", focalMm = 2.2, sensorWidthMm = 5.6) // 14 mm

    @Test
    fun `an S21-like phone gives the main lens, not the ultra-wide or the second camera with a bigger sensor`() {
        val second = BackLens("3", focalMm = 6.0, sensorWidthMm = 7.4) // 29 mm
        assertEquals(listOf(main, second), mainLenses(listOf(ultraWide, second, main)))
    }

    @Test
    fun `one camera only`() = assertEquals(listOf(main), mainLenses(listOf(main)))

    @Test
    fun `no values, or only an ultra-wide, gives nothing`() {
        assertEquals(emptyList<BackLens>(), mainLenses(emptyList()))
        assertEquals(emptyList<BackLens>(), mainLenses(listOf(BackLens("0", 0.0, 0.0), ultraWide)))
    }

    @Test
    fun `the same angle twice means the biggest sensor`() {
        val small = BackLens("4", focalMm = 4.0, sensorWidthMm = 6.0)
        val big = BackLens("5", focalMm = 6.0, sensorWidthMm = 9.0)
        assertEquals(listOf(big, small), mainLenses(listOf(small, big)))
    }

    @Test
    fun `a close-up camera with a tiny sensor is never the main lens`() {
        val closeUp = BackLens("4", focalMm = 1.87, sensorWidthMm = 2.8) // 24 mm
        assertEquals(listOf(main), mainLenses(listOf(closeUp, main)))
    }

    @Test
    fun `another camera only when the default one is surely not the main one`() {
        assertNull(betterThanDefault(main, listOf(main, ultraWide)))
        assertEquals(main, betterThanDefault(ultraWide, listOf(ultraWide, main)))
        assertNull(betterThanDefault(ultraWide, listOf(ultraWide)))
        assertNull(betterThanDefault(null, listOf(main)))
        assertNull(betterThanDefault(BackLens("0", 0.0, 0.0), listOf(main)))
    }

    @Test
    fun `the line on the camera screen`() {
        assertEquals("Main camera · 27 mm · 1080p · up to 60 fps", CameraInUse(main, 1080, 60).line())
        assertEquals("Main camera · 27 mm · 1080p", CameraInUse(main, 1080, null).line())
        assertEquals("1080p · up to 30 fps", CameraInUse(null, 1080, 30).line())
        assertEquals("Wide camera. Better: record with your camera app and import the video.", CameraInUse(ultraWide, 1080, 60).line())
        assertNull(CameraInUse(null, null, null).line())
    }
}
