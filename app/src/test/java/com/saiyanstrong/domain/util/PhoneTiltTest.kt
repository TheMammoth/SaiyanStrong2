package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class PhoneTiltTest {
    private val g = 9.81
    private fun sinDeg(deg: Double) = sin(Math.toRadians(deg))
    private fun cosDeg(deg: Double) = cos(Math.toRadians(deg))

    @Test
    fun `upright and both landscape ways are level`() {
        listOf(0.0 to g, g to 0.0, -g to 0.0, 0.0 to -g).forEach { (x, y) ->
            val tilt = PhoneTilt.fromGravity(x, y, 0.0)!!
            assertEquals(0.0, tilt.upDownDeg, 1e-6)
            assertEquals(0.0, tilt.sidewaysDeg, 1e-6)
            assertEquals(emptyList<String>(), tilt.corrections())
        }
    }

    @Test
    fun `pointing up or down is allowed to 10 degrees`() {
        assertTrue(PhoneTilt.fromGravity(0.0, g * cosDeg(9.0), g * sinDeg(9.0))!!.isUpDownOk)
        // Screen turned towards the ceiling (z up) = the back camera looks at the floor.
        val down = PhoneTilt.fromGravity(0.0, g * cosDeg(18.0), g * sinDeg(18.0))!!
        assertEquals(18.0, down.upDownDeg, 1e-6)
        assertEquals(listOf("Point the camera 18° up ↑"), down.corrections())
        val up = PhoneTilt.fromGravity(0.0, g * cosDeg(18.0), -g * sinDeg(18.0))!!
        assertEquals(listOf("Point the camera 18° down ↓"), up.corrections())
    }

    @Test
    fun `leaning sideways is allowed to 3 degrees, to either side and in landscape`() {
        assertTrue(PhoneTilt.fromGravity(g * sinDeg(2.0), g * cosDeg(2.0), 0.0)!!.isSidewaysOk)
        // Turned left (counter-clockwise), the left edge goes down and x reads up: +.
        listOf(5.0, 95.0, -85.0).forEach { deg ->
            val tilt = PhoneTilt.fromGravity(g * sinDeg(deg), g * cosDeg(deg), 0.0)!!
            assertEquals("turned $deg", 5.0, tilt.sidewaysDeg, 1e-6)
            assertFalse(tilt.isSidewaysOk)
            assertEquals(listOf("Turn the phone 5° right ↻"), tilt.corrections())
        }
        listOf(-5.0, 85.0, -95.0).forEach { deg ->
            val tilt = PhoneTilt.fromGravity(g * sinDeg(deg), g * cosDeg(deg), 0.0)!!
            assertEquals(listOf("Turn the phone 5° left ↺"), tilt.corrections())
        }
    }

    @Test
    fun `flat on a table has no sideways, free fall has no reading`() {
        assertEquals(0.0, PhoneTilt.fromGravity(0.3, 0.2, g)!!.sidewaysDeg, 0.0)
        assertNull(PhoneTilt.fromGravity(0.0, 0.0, 0.0))
    }
}
