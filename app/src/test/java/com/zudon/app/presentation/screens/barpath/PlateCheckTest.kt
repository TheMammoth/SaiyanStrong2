package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.domain.util.PlateTiltCalculator
import com.zudon.app.util.barpath.PlateOutline
import com.zudon.app.util.barpath.PlateWarning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateCheckTest {
    private val scores = mapOf(1_000L to 0.9, 2_000L to 0.4, 3_000L to 0.6)

    @Test
    fun `the least clear picture is asked about, once per clip`() {
        val question = SizeQuestion("clip.mp4")
        assertNull(question.next(warning = null, scores))
        assertEquals(2_000L, question.next(PlateWarning.UNSURE, scores))
        assertNull(question.next(PlateWarning.UNSURE, scores))
        assertNull(question.next(PlateWarning.HIDDEN, scores))
    }

    @Test
    fun `never a picture with a tap or a line set by hand`() {
        val question = SizeQuestion("clip.mp4")
        question.onDoneByUser(2_000L)
        assertEquals(3_000L, question.next(PlateWarning.HIDDEN, scores))

        val allDone = SizeQuestion("clip.mp4")
        scores.keys.forEach(allDone::onDoneByUser)
        assertNull(allDone.next(PlateWarning.UNSURE, scores))
    }

    @Test
    fun `a plate that is cut off is no question`() {
        val question = SizeQuestion("clip.mp4")
        assertNull(question.next(PlateWarning.OUT_OF_PICTURE, scores))
        assertEquals(2_000L, question.next(PlateWarning.UNSURE, scores))
    }

    @Test
    fun `the note about the camera angle comes above 30 degrees`() {
        assertNull(cameraAngleNote(null))
        assertNull(cameraAngleNote(PlateTilt(30.0, 1.0)))
        assertEquals(
            "The camera is far from the side. Put the outline around ONE big plate, not around all of them.",
            cameraAngleNote(PlateTilt(31.0, 1.0))
        )
    }

    @Test
    fun `the outline can be made smaller by hand with the camera far off the side`() {
        // The outline is around the whole stack: wide, where one plate from 50 degrees is narrow.
        val stack = PlateOutline(500.0, 800.0, 170.0, 200.0).toSelection(angleTrusted = true)
        val grab = outlineGrabAt(stack, 670f, 800f, 40f)
        assertEquals(OutlineGrab.WIDTH, grab)
        val plate = dragOutline(stack, grab!!, 628f, 800f, -42f, 0f)
        assertEquals(256f, plate.diameterVideo, 0.5f)
        assertEquals(400f, plate.heightVideo, 0.5f)
        assertTrue(plate.tilt!!.angleDeg > PlateTiltCalculator.TOO_FAR_OFF_ABOVE_DEG)
        assertEquals(OutlineGrab.HEIGHT, outlineGrabAt(plate, 500f, 1000f, 40f))
        assertEquals(OutlineGrab.MOVE, outlineGrabAt(plate, 520f, 850f, 40f))
    }

    @Test
    fun `the clip is tracked again only from 45 percent of the radius`() {
        val plate = PlateOutline(500.0, 800.0, 100.0, 100.0)
        assertFalse(plate.isElsewhere(500.0, 800.0))
        assertFalse(plate.isElsewhere(530.0, 830.0)) // 42%: the back plate of the same stack
        assertTrue(plate.isElsewhere(540.0, 830.0)) // 50%
    }
}
