package com.zudon.app.presentation.components

import com.zudon.app.presentation.theme.Slant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.min

class CutShapeTest {
    private val density = 2.5f
    private val seeds = List(200) { "box $it" }
    private val sizes = listOf(24f to 24f, 60f to 34f, 88f to 56f, 158f to 124f, 360f to 40f, 328f to 600f)

    private fun box(widthDp: Float, heightDp: Float, seed: String, lineDp: Float = 3f, slant: Slant = Slant.NONE) =
        cutBox(widthDp * density, heightDp * density, density, seed, lineDp * density, slant)

    private fun List<Corner>.inDp() = map { Corner(it.x / density, it.y / density) }

    /** Every size with every seed and the lines in use. */
    private fun everyBox(check: (name: String, width: Float, height: Float, box: CutBox) -> Unit) = sizes.forEach { (width, height) ->
        listOf(2f, 3f, 4f).forEach { line -> seeds.forEach { check("$it, $width x $height, line $line", width, height, box(width, height, it, line)) } }
    }

    @Test
    fun `corners stay inside the box and within their limit`() {
        listOf(320f to InkSizes.CORNER_WIDE, 120f to InkSizes.CORNER_MIDDLE, 60f to InkSizes.CORNER_NARROW).forEach { (width, limit) ->
            seeds.forEach { seed ->
                val (tl, tr, br, bl) = box(width, 48f, seed).corners.inDp()
                listOf(tl.x, tl.y, width - tr.x, tr.y, width - br.x, 48f - br.y, bl.x, 48f - bl.y)
                    .forEach { assertTrue("$seed: $it", it in -0.01f..min(limit, 48f / 7f) + 0.01f) }
            }
        }
    }

    @Test
    fun `the line goes at most 2 dp outside`() = everyBox { name, width, height, box ->
        box.outer.inDp().forEach { assertTrue("$name: $it", it.x in -2.01f..width + 2.01f && it.y in -2.01f..height + 2.01f) }
    }

    @Test
    fun `the line goes at most 12 dp inside, less in a small box`() = everyBox { name, width, height, box ->
        val limit = min(12f, min(width, height) / 5f) + 0.01f
        box.inner.inDp().forEach {
            val depth = minOf(it.x, it.y, width - it.x, height - it.y)
            assertTrue("$name: $depth", depth in -2f..limit)
        }
    }

    @Test
    fun `the fill never crosses itself`() = everyBox { name, _, _, box -> assertFalse(name, crossesItself(box.inner)) }

    @Test
    fun `the fill of a slanted box never crosses itself`() = seeds.forEach { seed ->
        listOf(Slant.LEFT, Slant.RIGHT).forEach { assertFalse("$seed $it", crossesItself(box(328f, 120f, seed, slant = it).inner)) }
    }

    @Test
    fun `same seed same shape, other seed other shape`() {
        assertEquals(box(200f, 60f, "exercise 3 set 1"), box(200f, 60f, "exercise 3 set 1"))
        assertNotEquals(box(200f, 60f, "exercise 3 set 1"), box(200f, 60f, "exercise 3 set 2"))
    }

    @Test
    fun `a panel that grows keeps its corners`() {
        val low = box(320f, 100f, "panel").corners
        val high = box(320f, 400f, "panel").corners
        assertEquals(low[0], high[0])
        assertEquals(low[1], high[1])
        assertEquals(low[2].x, high[2].x, 0.001f)
        assertEquals(low[3].x, high[3].x, 0.001f)
    }

    @Test
    fun `a side has a point about every 5 dp, but never more than 64`() {
        assertEquals(64, box(400f, 600f, "panel").bottom.size)
        assertTrue(box(100f, 100f, "panel").bottom.size in 17..20)
    }

    @Test
    fun `small boxes keep room for their text`() {
        seeds.forEach { seed ->
            val inner = box(28f, 24f, seed, lineDp = 2f).inner.inDp()
            // The free place in the middle: nothing of the line may be in it.
            inner.forEach { assertFalse("$seed: $it", it.x in 5f..23f && it.y in 5f..19f) }
        }
    }

    @Test
    fun `the slanted top drops on its own side`() {
        val least = (SLANT_DROP_DP - InkSizes.CORNER_WIDE) * density
        seeds.forEach { seed ->
            val right = box(320f, 100f, seed, slant = Slant.RIGHT).corners
            val left = box(320f, 100f, seed, slant = Slant.LEFT).corners
            assertTrue(right[0].y - right[1].y >= least)
            assertTrue(left[1].y - left[0].y >= least)
        }
    }

    @Test
    fun `the top of a sheet never leaves the sheet`() {
        seeds.forEach { seed ->
            val (edge, fill) = cutTop(360f * density, density, seed, 4f * density)
            (edge + fill).forEach { assertTrue("$seed: $it", it.y in 0f..12.01f * density) }
        }
    }

    private fun crossesItself(shape: List<Corner>): Boolean {
        fun side(a: Corner, b: Corner, c: Corner) = (b.x - a.x).toDouble() * (c.y - a.y) - (b.y - a.y).toDouble() * (c.x - a.x)
        val last = shape.lastIndex
        for (i in 0..last) for (j in i + 2..last) {
            if (i == 0 && j == last) continue
            val a = shape[i]
            val b = shape[i + 1]
            val c = shape[j]
            val d = shape[(j + 1) % shape.size]
            if (side(a, b, c) * side(a, b, d) < 0 && side(c, d, a) * side(c, d, b) < 0) return true
        }
        return false
    }
}
