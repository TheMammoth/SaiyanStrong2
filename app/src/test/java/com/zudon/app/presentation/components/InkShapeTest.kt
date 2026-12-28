package com.zudon.app.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class InkShapeTest {
    private val density = 2.5f
    private val seeds = List(200) { "box $it" }
    private val sizes = listOf(24f to 24f, 60f to 34f, 88f to 56f, 158f to 124f, 360f to 40f, 328f to 600f, 420f to 400f)

    private fun boxOf(width: Float, height: Float, seed: String) = cutBox(width * density, height * density, density, seed, 3f * density)

    private fun ink(width: Float, height: Float, seed: String, kind: BoxInk, roomX: Float = 12f, roomY: Float = 12f): InkShape =
        inkShape(boxOf(width, height, seed), width * density, height * density, density, seed, kind, roomX * density, roomY * density)

    private fun assertInside(kind: BoxInk, roomX: Float, roomY: Float) = sizes.forEach { (width, height) ->
        seeds.forEach { seed ->
            ink(width, height, seed, kind, roomX, roomY).spots.flatten().forEach {
                val x = it.x / density
                val y = it.y / density
                assertTrue(
                    "$seed, $width x $height: $x, $y",
                    x in -roomX - 0.01f..width + roomX + 0.01f && y in -roomY - 0.01f..height + roomY + 0.01f
                )
            }
        }
    }

    /** The hairs are the triangles, the dots have more points. */
    private fun InkShape.hairs() = spots.filter { it.size == 3 }
    private fun InkShape.dots() = spots.filter { it.size > 3 }

    @Test
    fun `the ink stays in the gap to its neighbour`() {
        BoxInk.entries.forEach { kind ->
            listOf(12f to 12f, 8f to 8f, 12f to 2f, 10f to 0f, 5f to 10f).forEach { (roomX, roomY) -> assertInside(kind, roomX, roomY) }
        }
    }

    @Test
    // 0.2 more: the sides aren't level, so the outermost of the parallel hairs ends a little further out. In these boxes it's 0.14 at most.
    fun `hairs go past the box only as far as their kind may`() = sizes.forEach { (width, height) ->
        seeds.forEach { seed ->
            listOf(BoxInk.WET to InkSizes.HAIR_WET, BoxInk.LITTLE to InkSizes.HAIR_LITTLE, BoxInk.SPILLED to InkSizes.HAIR_WET).forEach { (kind, most) ->
                ink(width, height, seed, kind, 40f, 40f).hairs().flatten().forEach {
                    val outside = maxOf(-it.x, -it.y, it.x - width * density, it.y - height * density) / density
                    assertTrue("$seed, $width x $height, $kind: $outside", outside <= most + 0.2f)
                }
            }
        }
    }

    @Test
    fun `each kind has its own amount of ink`() = seeds.forEach { seed ->
        fun amount(kind: BoxInk) = ink(328f, 120f, seed, kind).let { Triple(it.hairs().size, it.dots().size, it.dryLines.size) }
        assertEquals(Triple(5, 2, 3), amount(BoxInk.WET))
        assertEquals(Triple(3, 0, 0), amount(BoxInk.LITTLE))
        assertEquals(Triple(8, 2, 3), amount(BoxInk.SPILLED))
        assertEquals(Triple(0, 0, 0), amount(BoxInk.CLEAN))
    }

    @Test
    fun `the brush is at the thickest end of a line`() = seeds.forEach { seed ->
        val box = boxOf(328f, 120f, seed)
        val side = box.ends.indices.maxBy { box.ends[it].end }
        val corner = box.outer[(side + 1) % 4]
        ink(328f, 120f, seed, BoxInk.WET).hairs().flatten().forEach {
            assertTrue(seed, hypot(it.x - corner.x, it.y - corner.y) <= 14f * density)
        }
    }

    @Test
    fun `without room there are no dots`() =
        assertTrue(ink(328f, 120f, "week", BoxInk.WET, roomX = 12f, roomY = 2f).dots().isEmpty())

    @Test
    fun `same seed same ink, other seed other ink`() {
        assertEquals(ink(328f, 120f, "week", BoxInk.WET), ink(328f, 120f, "week", BoxInk.WET))
        assertNotEquals(ink(328f, 120f, "week", BoxInk.WET), ink(328f, 120f, "month", BoxInk.WET))
    }

    @Test
    fun `a clean box has no ink`() = assertEquals(InkShape.None, ink(328f, 120f, "set 1", BoxInk.CLEAN))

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
