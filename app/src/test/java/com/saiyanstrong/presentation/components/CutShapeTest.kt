package com.saiyanstrong.presentation.components

import com.saiyanstrong.presentation.theme.Slant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutShapeTest {
    private val density = 2.5f
    private val seeds = List(200) { "box $it" }

    private fun box(widthDp: Float, heightDp: Float, seed: String, lineDp: Float = 3f, slant: Slant = Slant.NONE) =
        cutBox(widthDp * density, heightDp * density, density, seed, lineDp * density, slant)

    @Test
    fun `corners stay inside the box and within their limit`() {
        listOf(320f to 4f, 120f to 3f, 60f to 2f).forEach { (width, limit) ->
            seeds.forEach { seed ->
                val (tl, tr, br, bl) = box(width, 48f, seed).outer.map { Corner(it.x / density, it.y / density) }
                listOf(tl.x, tl.y, width - tr.x, tr.y, width - br.x, 48f - br.y, bl.x, 48f - bl.y)
                    .forEach { assertTrue("$seed: $it", it in 0f..limit + 0.01f) }
            }
        }
    }

    @Test
    fun `the fill lies inside the line`() {
        seeds.forEach { seed ->
            val box = box(200f, 60f, seed)
            val (tl, tr, br, bl) = box.outer
            val (itl, itr, ibr, ibl) = box.inner
            assertTrue(seed, itl.x > tl.x && itl.y > tl.y && itr.x < tr.x && itr.y > tr.y)
            assertTrue(seed, ibr.x < br.x && ibr.y < br.y && ibl.x > bl.x && ibl.y < bl.y)
        }
    }

    @Test
    fun `same seed same shape, other seed other shape`() {
        assertEquals(box(200f, 60f, "exercise 3 set 1"), box(200f, 60f, "exercise 3 set 1"))
        assertNotEquals(box(200f, 60f, "exercise 3 set 1"), box(200f, 60f, "exercise 3 set 2"))
    }

    @Test
    fun `a panel that grows keeps its top corners`() {
        val low = box(320f, 100f, "panel").outer
        val high = box(320f, 400f, "panel").outer
        assertEquals(low[0], high[0])
        assertEquals(low[1], high[1])
        assertEquals(low[2].x, high[2].x, 0.001f)
    }

    @Test
    fun `small boxes keep room for their text`() {
        seeds.forEach { seed ->
            val (tl, tr, br, bl) = box(28f, 24f, seed, lineDp = 2f).inner.map { Corner(it.x / density, it.y / density) }
            assertTrue(seed, minOf(tr.x, br.x) - maxOf(tl.x, bl.x) > 16f)
            assertTrue(seed, minOf(bl.y, br.y) - maxOf(tl.y, tr.y) > 12f)
        }
    }

    @Test
    fun `the slanted top drops on its own side`() {
        seeds.forEach { seed ->
            val right = box(320f, 100f, seed, slant = Slant.RIGHT).outer
            val left = box(320f, 100f, seed, slant = Slant.LEFT).outer
            assertTrue(right[0].y - right[1].y >= (SLANT_DROP_DP - 4f) * density)
            assertTrue(left[1].y - left[0].y >= (SLANT_DROP_DP - 4f) * density)
        }
    }
}
