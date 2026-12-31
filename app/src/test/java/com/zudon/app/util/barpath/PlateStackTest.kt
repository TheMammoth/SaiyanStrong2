package com.zudon.app.util.barpath

import java.util.Random
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shape of a stack of plates seen at an angle. No pictures needed. */
class PlateStackTest {

    /** Edges in every direction, the same ones every time. */
    private val edges = Random(3).let { random ->
        EdgeMap(FloatArray(SIDE * SIDE) { 20 * random.nextFloat() - 10 }, FloatArray(SIDE * SIDE) { 20 * random.nextFloat() - 10 }, SIDE, SIDE)
    }

    @Test
    fun `length 0 is exactly the plain oval`() {
        for ((a, b, rotation) in listOf(Triple(60.0, 75.0, 0.0), Triple(48.3, 75.7, 0.31), Triple(76.0, 74.0, -0.6))) {
            val oval = OutlineShape(a, b, rotation)
            val stack = PlateStack(0.0, 0.0, a, b, rotation, length = 0.0).shape()
            for ((x, y) in listOf(100.0 to 100.0, 93.7 to 104.2, 20.0 to 180.0)) {
                assertEquals(oval.score(edges, x, y), stack.score(edges, x, y), 0.0)
                assertEquals(oval.fineScore(edges, x, y), stack.fineScore(edges, x, y), 0.0)
                assertArrayEquals(oval.edgePerPoint(edges, x, y), stack.edgePerPoint(edges, x, y), 0f)
            }
        }
    }

    @Test
    fun `with a length each half is the oval's half, moved along the bar`() {
        val rotation = 0.3
        val length = 24.0
        val stack = PlateStack(0.0, 0.0, 50.0, 75.0, rotation, length).shape()
        val oval = OutlineShape(50.0, 75.0, rotation)
        val moveX = length / 2 * cos(rotation)
        val moveY = length / 2 * sin(rotation)
        val found = stack.edgePerPoint(edges, 100.0, 100.0)
        val outer = oval.edgePerPoint(edges, 100.0 + moveX, 100.0 + moveY)
        val inner = oval.edgePerPoint(edges, 100.0 - moveX, 100.0 - moveY)
        // The first and the last quarter of the points are on the side of the positive half axis.
        for (i in found.indices) {
            val expected = if (i <= 45 || i > 135) outer[i] else inner[i]
            assertEquals("point $i", expected, found[i], 0.02f)
        }
    }

    @Test
    fun `the vertical size of a plate and its limits`() {
        val stack = PlateStack(10.0, 20.0, 55.0, 75.0, 0.2, 30.0)
        assertEquals(2 * 55.0 * 75.0 / hypot(55 * cos(0.2), 75 * sin(0.2)), stack.verticalPx, 1e-9)
        assertEquals(150.0, stack.copy(rotation = 0.0).verticalPx, 1e-9)
        assertEquals(PlateOutline(10.0, 20.0, 70.0, 75.0, 0.2), stack.around)

        assertTrue(stack.isPossible(80.0))
        assertFalse("too big", stack.isPossible(75.0))
        assertFalse("too long", stack.copy(length = 61.0).isPossible(80.0))
        assertFalse("shorter than nothing", stack.copy(length = -1.0).isPossible(80.0))
        assertFalse("too narrow", stack.copy(a = 30.0).isPossible(80.0))
        assertFalse("wider than high", stack.copy(a = 78.0).isPossible(80.0))
        assertFalse("turned too far", stack.copy(rotation = -0.7).isPossible(80.0))
    }

    private companion object {
        const val SIDE = 200
    }
}
