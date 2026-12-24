package com.saiyanstrong.util.barpath

import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The follow rules on a drawn edge: a ring of radius [R] whose brightness changes across it. */
class EdgeFollowerTest {

    /** The edges of a plate at ([x],[y]); [clear] = how strong they are, [isThere] = which part isn't behind something. */
    private fun plateAt(x: Double, y: Double, clear: Double = 7.0, isThere: (dx: Double, dy: Double) -> Boolean = { _, _ -> true }) =
        { cx: Double, cy: Double, half: Double ->
            val left = (cx - half).toInt()
            val top = (cy - half).toInt()
            val side = (2 * half).toInt()
            val gx = FloatArray(side * side)
            val gy = FloatArray(side * side)
            for (row in 0 until side) for (column in 0 until side) {
                val dx = left + column - x
                val dy = top + row - y
                val fromMiddle = hypot(dx, dy)
                if (fromMiddle < 1 || !isThere(dx, dy)) continue
                val strength = clear * exp(-(fromMiddle - R) * (fromMiddle - R) / (2 * 2.0 * 2.0))
                gx[row * side + column] = (strength * dx / fromMiddle).toFloat()
                gy[row * side + column] = (strength * dy / fromMiddle).toFloat()
            }
            EdgeMap(gx, gy, side, side, left, top)
        }

    private val nothing = { x: Double, y: Double, half: Double -> plateAt(x, y, clear = 0.0)(x, y, half) }

    @Test
    fun `stays on the centre of a moving plate`() {
        val follower = EdgeFollower(PlateOutline(300.0, 400.0, R, R))
        for (i in 1..60) {
            val x = 300 + 4 * sin(i / 6.0)
            val y = 400 - 6.0 * i
            val point = follower.step(FRAME_US, plateAt(x, y))
            assertFalse("lost at $i", point.lost)
            assertEquals("x at $i", x, point.x, 0.5)
            assertEquals("y at $i", y, point.y, 0.5)
        }
    }

    @Test
    fun `waits while the plate is covered and finds it again a bit further on`() {
        val follower = EdgeFollower(PlateOutline(300.0, 400.0, R, R))
        repeat(10) { follower.step(FRAME_US, plateAt(300.0, 400.0)) }
        repeat(20) {
            val point = follower.step(FRAME_US, nothing)
            assertTrue(point.lost)
            assertEquals(300.0, point.x, 0.5)
            assertEquals(400.0, point.y, 0.5)
        }
        assertEquals(20 * FRAME_US, follower.lostUs)
        val back = follower.step(FRAME_US, plateAt(305.0, 370.0))
        assertFalse(back.lost)
        assertEquals(305.0, back.x, 0.5)
        assertEquals(370.0, back.y, 0.5)
        assertEquals(0L, follower.lostUs)
    }

    @Test
    fun `an edge that is much weaker than usual counts as covered`() {
        val follower = EdgeFollower(PlateOutline(300.0, 400.0, R, R))
        repeat(10) { follower.step(FRAME_US, plateAt(300.0, 400.0)) }
        assertTrue(follower.step(FRAME_US, plateAt(300.0, 400.0, clear = 4.0)).lost)
    }

    @Test
    fun `goes on from a new tap`() {
        val follower = EdgeFollower(PlateOutline(300.0, 400.0, R, R))
        repeat(10) { follower.step(FRAME_US, plateAt(300.0, 400.0)) }
        repeat(5) { follower.step(FRAME_US, nothing) }
        follower.moveTo(500.0, 200.0)
        val point = follower.step(FRAME_US, plateAt(502.0, 197.0))
        assertFalse(point.lost)
        assertEquals(502.0, point.x, 0.5)
        assertEquals(197.0, point.y, 0.5)
    }

    @Test
    fun `follows a plate with one side behind a post`() {
        val follower = EdgeFollower(PlateOutline(300.0, 400.0, R, R), sideCovered = true)
        for (i in 1..40) {
            val y = 400 - 5.0 * i
            val point = follower.step(FRAME_US, plateAt(300.0, y) { dx, _ -> dx > -0.6 * R })
            assertFalse("lost at $i", point.lost)
            assertEquals("y at $i", y, point.y, 0.5)
        }
    }

    @Test
    fun `which side is missing`() {
        val shape = OutlineShape(R, R, 0.0)
        fun quarters(isThere: (Double, Double) -> Boolean) =
            shape.quarters(shape.edgePerPoint(plateAt(200.0, 200.0, isThere = isThere)(200.0, 200.0, 150.0), 200.0, 200.0))
        val all = quarters { _, _ -> true }
        assertFalse(all.oneSideCovered)
        assertFalse(all.hidden)
        val withoutLeft = quarters { dx, _ -> dx > -0.6 * R }
        assertTrue(withoutLeft.oneSideCovered && withoutLeft.isLeftCovered)
        assertFalse(withoutLeft.hidden)
        assertTrue("both sides", quarters { dx, _ -> dx > -0.6 * R && dx < 0.6 * R }.hidden)
        assertTrue("top", quarters { _, dy -> dy > -0.6 * R }.hidden)
    }

    private companion object {
        const val R = 100.0
        const val FRAME_US = 16_667L
    }
}
