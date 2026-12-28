package com.zudon.app.presentation.components

import com.zudon.app.presentation.theme.Slant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class CutShapeTest {
    private val density = 2.5f
    private val seeds = List(200) { "box $it" }
    private val sizes = listOf(24f to 24f, 48f to 48f, 60f to 34f, 88f to 56f, 158f to 124f, 360f to 40f, 328f to 600f, 420f to 400f)

    private fun box(widthDp: Float, heightDp: Float, seed: String, lineDp: Float = 3f, slant: Slant = Slant.NONE) =
        cutBox(widthDp * density, heightDp * density, density, seed, lineDp * density, slant)

    private fun List<Corner>.inDp() = map { Corner(it.x / density, it.y / density) }

    /** Every size with every seed and the lines in use. */
    private fun everyBox(check: (name: String, width: Float, height: Float, box: CutBox) -> Unit) = sizes.forEach { (width, height) ->
        listOf(1.5f, 2f, 3f, 4f, 6f).forEach { line -> seeds.forEach { check("$it, $width x $height, line $line", width, height, box(width, height, it, line)) } }
    }

    /** How far each corner of a box stands inwards, to the side and up or down. */
    private fun depths(corners: List<Corner>, width: Float, height: Float): List<Pair<Float, Float>> =
        corners.mapIndexed { i, it -> (if (i == 0 || i == 3) it.x else width - it.x) to (if (i < 2) it.y else height - it.y) }

    @Test
    fun `every side is one straight line`() = everyBox { name, _, _, box ->
        assertEquals(name, listOf(4, 4, 4, 4), listOf(box.outer.size, box.inner.size, box.middle.size, box.ends.size))
    }

    @Test
    fun `nothing goes outside the bounds`() = everyBox { name, width, height, box ->
        (box.outer + box.inner + box.middle).inDp().forEach {
            assertTrue("$name: $it", it.x in -0.01f..width + 0.01f && it.y in -0.01f..height + 0.01f)
        }
    }

    @Test
    fun `corners stay within their limit`() {
        listOf(320f to InkSizes.CORNER_WIDE, 120f to InkSizes.CORNER_MIDDLE, 60f to InkSizes.CORNER_NARROW).forEach { (width, limit) ->
            seeds.forEach { seed ->
                depths(box(width, 48f, seed).outer.inDp(), width, 48f).forEach { (x, y) ->
                    assertTrue("$seed: $x, $y", max(x, y) <= min(limit, 48f / 6f) + 0.01f)
                }
            }
        }
    }

    @Test
    fun `one corner stands far in, the one across from it a little, the others hardly`() = seeds.forEach { seed ->
        // A thin line, so the corners have their whole limit.
        val far = InkSizes.CORNER_WIDE
        val inwards = depths(box(328f, 200f, seed, lineDp = 1f).outer.inDp(), 328f, 200f)
        val deep = inwards.indices.maxBy { inwards[it].first }
        inwards.forEachIndexed { i, (x, y) ->
            val part = when (i) {
                deep -> InkSizes.FAR_CORNER
                (deep + 2) % 4 -> InkSizes.CORNER_ACROSS
                else -> InkSizes.OTHER_CORNERS
            }
            listOf(x, y).forEach { assertTrue("$seed, corner $i: $it", it in far * part.start - 0.01f..far * part.endInclusive + 0.01f) }
        }
    }

    @Test
    fun `corner and line together stay within 12 dp, less in a small box`() = everyBox { name, width, height, box ->
        val limit = min(12f, min(width, height) * 0.3f) + 0.01f
        depths(box.inner.inDp(), width, height).forEach { (x, y) -> assertTrue("$name: $x, $y", x in 0f..limit && y in 0f..limit) }
    }

    @Test
    fun `the fill is convex, so it never crosses itself`() {
        everyBox { name, _, _, box -> assertTrue(name, isConvex(box.inner) && isConvex(box.middle)) }
        seeds.forEach { seed ->
            listOf(Slant.LEFT, Slant.RIGHT).forEach { assertTrue("$seed $it", isConvex(box(328f, 120f, seed, slant = it).inner)) }
        }
    }

    @Test
    fun `the two ends of a line are clearly different, and neighbours go the other way`() = everyBox { name, _, _, box ->
        box.ends.forEach { assertTrue("$name: $it", max(it.start, it.end) >= 1.5f * min(it.start, it.end)) }
        val isThicker = box.ends.map { it.end > it.start }
        assertTrue(name, isThicker[0] == isThicker[2] && isThicker[1] == isThicker[3] && isThicker[0] != isThicker[1])
    }

    @Test
    fun `same seed same shape, other seed other shape`() {
        assertEquals(box(200f, 60f, "exercise 3 set 1"), box(200f, 60f, "exercise 3 set 1"))
        assertNotEquals(box(200f, 60f, "exercise 3 set 1"), box(200f, 60f, "exercise 3 set 2"))
    }

    @Test
    fun `a panel that grows keeps its corners`() = seeds.forEach { seed ->
        val low = depths(box(320f, 100f, seed).outer.inDp(), 320f, 100f)
        val high = depths(box(320f, 400f, seed).outer.inDp(), 320f, 400f)
        low.zip(high).forEach { (a, b) ->
            assertEquals(seed, a.first, b.first, 0.01f)
            assertEquals(seed, a.second, b.second, 0.01f)
        }
    }

    @Test
    fun `the slanted top drops on its own side`() {
        val least = (SLANT_DROP_DP - InkSizes.CORNER_WIDE) * density
        seeds.forEach { seed ->
            val right = box(320f, 100f, seed, slant = Slant.RIGHT).outer
            val left = box(320f, 100f, seed, slant = Slant.LEFT).outer
            assertTrue(right[0].y - right[1].y >= least)
            assertTrue(left[1].y - left[0].y >= least)
        }
    }

    @Test
    fun `the top of a sheet is one line, higher on one side, that never leaves the sheet`() = seeds.forEach { seed ->
        val (edge, fill) = cutTop(360f * density, density, seed, 4f * density)
        assertEquals(listOf(0f, 360f * density), edge.map { it.x })
        assertEquals(listOf(0f, 360f * density), fill.map { it.x })
        assertNotEquals(seed, edge[0].y, edge[1].y)
        (edge + fill).forEach { assertTrue("$seed: $it", it.y in 0f..12.01f * density) }
        val (left, right) = fill.zip(edge) { below, above -> below.y - above.y }
        assertTrue("$seed: $left, $right", max(left, right) >= 1.5f * min(left, right))
    }

    /** Clockwise on the screen: every corner turns right. */
    private fun isConvex(shape: List<Corner>) = shape.indices.all { i ->
        val a = shape[i]
        val b = shape[(i + 1) % shape.size]
        val c = shape[(i + 2) % shape.size]
        (b.x - a.x).toDouble() * (c.y - b.y) - (b.y - a.y).toDouble() * (c.x - b.x) > 0
    }
}
