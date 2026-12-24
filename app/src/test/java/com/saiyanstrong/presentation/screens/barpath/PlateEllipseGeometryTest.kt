package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.util.barpath.PlateOutline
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
    fun `handles turn with the outline`() {
        // Turned 90 degrees: the width handle sits below the centre.
        val turned = sel.copy(rotationDeg = 90f)
        assertEquals(OutlineGrab.WIDTH, outlineGrabAt(turned, 500f, 702f, 20f))
        assertEquals(500f, dragOutline(turned, OutlineGrab.WIDTH, 500f, 750f, 0f, 0f).diameterVideo, 0.01f)
    }

    @Test
    fun `an outline can't be dragged to nothing`() {
        assertEquals(10f, dragOutline(sel, OutlineGrab.WIDTH, 500f, 500f, 0f, 0f).diameterVideo)
    }

    @Test
    fun `the width is the axis nearest to horizontal`() {
        val upright = PlateOutline(500.0, 400.0, a = 200.0, b = 150.0, rotation = Math.toRadians(80.0)).toSelection()
        assertEquals(300f, upright.diameterVideo, 0.01f)
        assertEquals(400f, upright.heightVideo, 0.01f)
        assertEquals(-10f, upright.rotationDeg, 0.01f)
        val flat = PlateOutline(500.0, 400.0, a = 200.0, b = 150.0, rotation = Math.toRadians(-170.0)).toSelection()
        assertEquals(400f, flat.diameterVideo, 0.01f)
        assertEquals(10f, flat.rotationDeg, 0.01f)
        val back = flat.toOutline()
        assertEquals(200.0, back.a, 0.01)
        assertEquals(150.0, back.b, 0.01)
    }
}
