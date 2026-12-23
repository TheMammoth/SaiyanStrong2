package com.saiyanstrong.presentation.screens.barpath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlateEllipseGeometryTest {
    private val sel = PlateSelectionUi(500f, 500f, diameterVideo = 400f, heightVideo = 300f)

    @Test
    fun `handles and inside pick the right grab`() {
        assertEquals(OutlineGrab.WIDTH, outlineGrabAt(sel, 705f, 502f, 20f))
        assertEquals(OutlineGrab.HEIGHT, outlineGrabAt(sel, 500f, 348f, 20f))
        assertEquals(OutlineGrab.MOVE, outlineGrabAt(sel, 520f, 520f, 20f))
        assertNull(outlineGrabAt(sel, 900f, 900f, 20f))
    }

    @Test
    fun `dragging resizes one axis or moves`() {
        assertEquals(500f, dragOutline(sel, OutlineGrab.WIDTH, 750f, 500f, 0f, 0f).diameterVideo)
        assertEquals(300f, dragOutline(sel, OutlineGrab.WIDTH, 750f, 500f, 0f, 0f).heightVideo)
        assertEquals(200f, dragOutline(sel, OutlineGrab.HEIGHT, 500f, 400f, 0f, 0f).heightVideo)
        val moved = dragOutline(sel, OutlineGrab.MOVE, 0f, 0f, 10f, -5f)
        assertEquals(510f, moved.centerXVideo)
        assertEquals(495f, moved.centerYVideo)
    }

    @Test
    fun `a plain circle stays round when resized`() {
        val circle = PlateSelectionUi(500f, 500f, 400f, isCircle = true)
        assertEquals(500f, dragOutline(circle, OutlineGrab.WIDTH, 750f, 500f, 0f, 0f).heightVideo)
        assertEquals(300f, dragOutline(circle, OutlineGrab.HEIGHT, 500f, 350f, 0f, 0f).diameterVideo)
    }

    @Test
    fun `handles turn with the outline`() {
        // Turned 90 degrees: the width handle sits below the centre.
        val turned = sel.copy(rotationDeg = 90f)
        assertEquals(OutlineGrab.WIDTH, outlineGrabAt(turned, 500f, 702f, 20f))
        assertEquals(500f, dragOutline(turned, OutlineGrab.WIDTH, 500f, 750f, 0f, 0f).diameterVideo, 0.01f)
    }

    @Test
    fun `tap on the outer rim picks the big plate of a concentric stack`() {
        val small = PlateSelectionUi(500f, 500f, 200f)
        val big = PlateSelectionUi(500f, 500f, 400f)
        assertEquals(1, candidateRimAt(listOf(small, big), 698f, 500f, 30f))
        assertEquals(0, candidateRimAt(listOf(small, big), 598f, 500f, 30f))
        assertNull(candidateRimAt(listOf(small, big), 650f, 500f, 30f))
    }
}
