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
            assertEquals("Phone level", tilt.label())
        }
    }

    @Test
    fun `pointing up or down is allowed to 10 degrees`() {
        assertTrue(PhoneTilt.fromGravity(0.0, g * cosDeg(9.0), g * sinDeg(9.0))!!.isUpDownOk)
        val down = PhoneTilt.fromGravity(0.0, g * cosDeg(18.0), -g * sinDeg(18.0))!!
        assertEquals(18.0, down.upDownDeg, 1e-6)
        assertEquals("Phone tilted 18° up or down", down.label())
    }

    @Test
    fun `leaning sideways is allowed to 3 degrees, to either side and in landscape`() {
        assertTrue(PhoneTilt.fromGravity(g * sinDeg(2.0), g * cosDeg(2.0), 0.0)!!.isSidewaysOk)
        listOf(5.0, -5.0, 85.0, 95.0, -95.0).forEach { deg ->
            val tilt = PhoneTilt.fromGravity(g * sinDeg(deg), g * cosDeg(deg), 0.0)!!
            assertEquals("turned $deg", 5.0, tilt.sidewaysDeg, 1e-6)
            assertFalse(tilt.isSidewaysOk)
        }
    }

    @Test
    fun `flat on a table has no sideways, free fall has no reading`() {
        assertEquals(0.0, PhoneTilt.fromGravity(0.3, 0.2, g)!!.sidewaysDeg, 0.0)
        assertNull(PhoneTilt.fromGravity(0.0, 0.0, 0.0))
    }
}
