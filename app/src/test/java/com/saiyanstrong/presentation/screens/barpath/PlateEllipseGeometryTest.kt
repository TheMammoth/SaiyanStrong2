package com.saiyanstrong.presentation.screens.barpath

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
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

    @Test
    fun `warns only about a bigger plate that has the chosen one inside`() {
        val chosen = PlateSelectionUi(500f, 500f, 200f)
        val outer = PlateSelectionUi(510f, 490f, 340f)
        val nextToIt = PlateSelectionUi(800f, 500f, 400f)
        val sameRim = PlateSelectionUi(500f, 500f, 210f)
        assertEquals(outer, biggerPlateBehind(listOf(outer, nextToIt, sameRim, chosen), chosen))
        assertNull(biggerPlateBehind(listOf(outer, nextToIt, sameRim, chosen), outer))
    }

    @Test
    fun `tap far from the middle is noticed and shrinks the tracked patch`() {
        val plate = PlateSelectionUi(500f, 500f, 400f) // radius 200
        assertFalse(isTapOffCentre(TapPoint(530f, 500f), plate))
        assertTrue(isTapOffCentre(TapPoint(500f, 442f), plate))
        assertEquals(200.0, trackerRadiusPx(TapPoint(500f, 442f), plate), 1e-6)
        assertEquals(110.0 / 0.65, trackerRadiusPx(TapPoint(500f, 410f), plate), 1e-3)
        assertEquals(100.0, trackerRadiusPx(TapPoint(500f, 100f), plate), 1e-6)
    }

    @Test
    fun `moving a guessed outline makes it the user's own`() {
        val guess = sel.copy(found = false)
        assertTrue(dragOutline(guess, OutlineGrab.MOVE, 0f, 0f, 5f, 0f).found)
    }
}
