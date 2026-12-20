package com.saiyanstrong.data.video

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameGeometryTest {

    @Test
    fun `4K portrait stored upright becomes 720x1280`() {
        val geo = frameGeometry(2160, 3840, 0, 1280)
        assertEquals(720, geo.outWidth)
        assertEquals(1280, geo.outHeight)
        assertEquals(1.0 / 3.0, geo.scale, 1e-9)
    }

    @Test
    fun `4K stored landscape with 90 rotation comes out upright portrait`() {
        val geo = frameGeometry(3840, 2160, 90, 1280)
        assertEquals(2160, geo.displayWidth)
        assertEquals(3840, geo.displayHeight)
        assertEquals(720, geo.outWidth)
        assertEquals(1280, geo.outHeight)
        // Resize happens before the rotation, so it targets the stored (landscape) orientation.
        assertEquals(1280, geo.resizeWidth)
        assertEquals(720, geo.resizeHeight)
    }

    @Test
    fun `1080p with 270 rotation scales by two thirds`() {
        val geo = frameGeometry(1920, 1080, 270, 1280)
        assertEquals(720, geo.outWidth)
        assertEquals(1280, geo.outHeight)
        assertEquals(2.0 / 3.0, geo.scale, 1e-9)
    }

    @Test
    fun `180 rotation keeps landscape dimensions`() {
        val geo = frameGeometry(1920, 1080, 180, 1280)
        assertEquals(1280, geo.outWidth)
        assertEquals(720, geo.outHeight)
        assertEquals(1280, geo.resizeWidth)
    }

    @Test
    fun `small video is never upscaled`() {
        val geo = frameGeometry(640, 480, 0, 1280)
        assertEquals(640, geo.outWidth)
        assertEquals(480, geo.outHeight)
        assertEquals(1.0, geo.scale, 0.0)
    }

    @Test
    fun `scale maps analysis points back to the source`() {
        val geo = frameGeometry(3840, 2160, 90, 1280)
        // Bottom-right analysis pixel maps back to the bottom-right of the upright 2160x3840 source.
        assertEquals(2160.0, geo.outWidth / geo.scale, 1e-6)
        assertEquals(3840.0, geo.outHeight / geo.scale, 1e-6)
    }

    @Test
    fun `rotation is normalised`() {
        assertEquals(270, normalizeRotation(-90))
        assertEquals(90, normalizeRotation(450))
        assertEquals(0, normalizeRotation(360))
        assertEquals(0, normalizeRotation(45))
    }
}
