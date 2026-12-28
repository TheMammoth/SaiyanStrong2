package com.zudon.app.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InkShapeTest {
    private val density = 2.5f
    private val seeds = List(200) { "box $it" }
    private val sizes = listOf(60f to 34f, 88f to 56f, 158f to 124f, 360f to 40f, 328f to 600f)

    private fun ink(width: Float, height: Float, seed: String, kind: BoxInk, roomX: Float = 12f, roomY: Float = 10f): InkShape {
        val line = 3f * density
        val box = cutBox(width * density, height * density, density, seed, line)
        return inkShape(box, width * density, height * density, density, seed, line, kind, roomX * density, roomY * density)
    }

    private fun assertInside(kind: BoxInk, roomX: Float, roomY: Float, limitX: Float = roomX, limitY: Float = roomY) =
        sizes.forEach { (width, height) ->
            seeds.forEach { seed ->
                ink(width, height, seed, kind, roomX, roomY).spots.flatten().forEach {
                    val x = it.x / density
                    val y = it.y / density
                    assertTrue(
                        "$seed, $width x $height: $x, $y",
                        x in -limitX - 0.01f..width + limitX + 0.01f && y in -limitY - 0.01f..height + limitY + 0.01f
                    )
                }
            }
        }

    @Test
    fun `streaks and drips stay inside their limits`() {
        assertInside(BoxInk.WET, 12f, 10f)
        assertInside(BoxInk.LITTLE, 12f, 10f)
        assertInside(BoxInk.SPILLED, 20f, 16f)
    }

    @Test
    fun `the ink stays in the gap to its neighbour`() {
        assertInside(BoxInk.WET, 8f, 8f)
        assertInside(BoxInk.LITTLE, 8f, 8f)
        assertInside(BoxInk.WET, 12f, 2f)
        assertInside(BoxInk.WET, 10f, 0f)
    }

    @Test
    fun `same seed same ink, other seed other ink`() {
        assertEquals(ink(328f, 120f, "week", BoxInk.WET), ink(328f, 120f, "week", BoxInk.WET))
        assertNotEquals(ink(328f, 120f, "week", BoxInk.WET), ink(328f, 120f, "month", BoxInk.WET))
    }

    @Test
    fun `a clean box has no ink`() = assertEquals(InkShape.None, ink(328f, 120f, "set 1", BoxInk.CLEAN))

    @Test
    fun `only big boxes have dry lines`() {
        assertTrue(ink(88f, 46f, "Finish", BoxInk.LITTLE).dryLines.isEmpty())
        assertEquals(InkSizes.DRY_LINES, ink(328f, 120f, "week", BoxInk.WET).dryLines.size)
    }

    @Test
    fun `all spots go the same way round, so they leave no holes`() = seeds.forEach { seed ->
        ink(328f, 120f, seed, BoxInk.SPILLED).spots.forEach { spot ->
            val area = spot.indices.sumOf { i ->
                val a = spot[i]
                val b = spot[(i + 1) % spot.size]
                (a.x * b.y - b.x * a.y).toDouble()
            }
            assertTrue(seed, area >= 0)
        }
    }

    @Test
    fun `the size decides between wet and little`() {
        assertEquals(BoxInk.WET, inkOf(141f, 39f, null, isPlain = false))
        assertEquals(BoxInk.LITTLE, inkOf(140f, 39f, null, isPlain = false))
        assertEquals(BoxInk.LITTLE, inkOf(328f, 38f, null, isPlain = false))
        assertEquals(BoxInk.CLEAN, inkOf(328f, 33f, null, isPlain = false))
    }

    @Test
    fun `the caller decides about clean and spilled, a plain box never has ink`() {
        assertEquals(BoxInk.CLEAN, inkOf(328f, 120f, BoxInk.CLEAN, isPlain = false))
        assertEquals(BoxInk.SPILLED, inkOf(328f, 120f, BoxInk.SPILLED, isPlain = false))
        assertEquals(BoxInk.CLEAN, inkOf(328f, 120f, null, isPlain = true))
        assertEquals(BoxInk.CLEAN, inkOf(328f, 120f, BoxInk.SPILLED, isPlain = true))
    }
}
