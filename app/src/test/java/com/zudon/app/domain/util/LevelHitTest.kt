package com.zudon.app.domain.util

import com.zudon.app.domain.model.ZudonStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelHitTest {
    private val newLevels = ZudonStage.entries.drop(1)
    private val hits = newLevels.map(::hitOf)

    @Test
    fun `every number grows or stays the same from level to level`() {
        val numbers = listOf<Pair<String, (LevelHit) -> Float>>(
            "word" to { it.wordSp.toFloat() }, "shake" to { it.shakeDp }, "calms down later" to { -it.calm }, "hold" to { it.holdS },
            "comes from" to { it.fromScale }, "cracks" to { it.cracks.toFloat() }, "reach" to { it.reach },
            "splinters" to { it.splinters.toFloat() }, "tilt" to { it.tiltDegrees }, "vibration" to { it.vibrationMs.toFloat() },
            "strength" to { it.vibrationStrength.toFloat() }, "end" to { it.endS }
        )
        numbers.forEach { (name, of) ->
            hits.zipWithNext().forEach { (lower, higher) -> assertTrue("$name of ${higher.word}", of(higher) >= of(lower)) }
        }
    }

    @Test
    fun `a phone can vibrate that strong`() = hits.forEach { assertTrue(it.vibrationMs > 0 && it.vibrationStrength in 1..255) }

    @Test
    fun `at first there is only the old body`() = hits.forEach { hit ->
        for (seconds in listOf(0f, 0.2f, 0.349f)) {
            assertEquals(0f, hit.panelAlpha(seconds), 0f)
            assertNothingHit(hit, seconds)
        }
    }

    @Test
    fun `he comes from far and gets faster`() = hits.forEach { hit ->
        assertEquals(hit.fromScale, hit.panelScale(0.35f), 0.001f)
        val first = hit.panelScale(0.35f) - hit.panelScale(0.45f)
        val second = hit.panelScale(0.45f) - hit.panelScale(0.549f)
        assertTrue(second > first)
        assertNothingHit(hit, 0.5f)
    }

    private fun assertNothingHit(hit: LevelHit, seconds: Float) {
        assertFalse(hit.isWhite(seconds))
        assertEquals(0f, hit.shakeXDp(seconds), 0f)
        assertEquals(0f, hit.shakeYDp(seconds), 0f)
        assertEquals(0f, hit.crackGrowth(seconds), 0f)
        assertEquals(0f, hit.wordScale(seconds), 0f)
        assertEquals(0f, hit.nameAlpha(seconds), 0f)
        assertEquals(0f, hit.tilt(seconds), 0f)
    }

    @Test
    fun `when he lands he has his size and everything stands still`() = hits.forEach { hit ->
        val seconds = LAND_S + hit.holdS / 2
        assertEquals(1f, hit.panelScale(seconds), 0.001f)
        assertEquals(1f, hit.panelAlpha(seconds), 0f)
        assertTrue(hit.isWhite(LAND_S))
        assertEquals(0f, hit.shakeYDp(seconds), 0f)
        assertEquals(0f, hit.crackGrowth(seconds), 0f)
        assertTrue(hit.wordScale(seconds) > 1f)
    }

    @Test
    fun `he is white only once and never longer than 50 ms`() = hits.forEach { hit ->
        val white = (0..3000).map { hit.isWhite(it / 1000f) }
        assertTrue(white.count { it } in 1..51)
        assertEquals(1, white.zipWithNext().count { (before, now) -> !before && now })
    }

    @Test
    fun `after the hit it shakes and calms down`() = hits.forEach { hit ->
        val start = LAND_S + hit.holdS
        fun most(from: Float) = (0..99).maxOf { kotlin.math.abs(hit.shakeXDp(from + it / 1000f)) }
        assertTrue(most(start) > hit.shakeDp / 2)
        assertTrue(most(start + 0.3f) < most(start))
        assertTrue((0..3000).all { kotlin.math.abs(hit.shakeXDp(it / 1000f)) <= hit.shakeDp })
    }

    @Test
    fun `at the end cracks, tilt, word and name stay and nothing moves`() = hits.forEach { hit ->
        for (seconds in listOf(hit.endS, hit.endS + 10)) {
            assertEquals(1f, hit.panelScale(seconds), 0.001f)
            assertEquals(1f, hit.panelAlpha(seconds), 0f)
            assertEquals(1f, hit.crackGrowth(seconds), 0f)
            assertEquals(-hit.tiltDegrees, hit.tilt(seconds), 0.001f)
            assertEquals(1f, hit.wordScale(seconds), 0f)
            assertEquals(1f, hit.nameAlpha(seconds), 0f)
            assertEquals(0f, hit.shakeXDp(seconds), 0f)
            assertEquals(0f, hit.shakeYDp(seconds), 0f)
            assertFalse(hit.isWhite(seconds))
            assertTrue(hit.since(seconds) >= hit.splintersS - 0.001f)
        }
    }

    @Test
    fun `the word has its full size on a usual phone and gets smaller where there is less room`() {
        assertEquals(100f, HitWord.sizeDp(100f, 3, panelWidth = 379f, panelHeight = 361f, nameWidth = 160f, nameHeight = 114f), 0f)
        val onItsSide = HitWord.sizeDp(100f, 3, panelWidth = 390f, panelHeight = 240f, nameWidth = 230f, nameHeight = 114f)
        assertTrue(onItsSide in 24f..80f)
        assertEquals(0f, HitWord.sizeDp(100f, 3, panelWidth = 20f, panelHeight = 20f, nameWidth = 20f, nameHeight = 20f), 0f)
    }

    @Test
    fun `the word never covers the name`() {
        for (nameWidth in listOf(140f, 240f, 340f)) for (panelHeight in listOf(240f, 290f, 380f)) for (letters in 2..3) {
            val size = HitWord.sizeDp(150f, letters, 360f, panelHeight, nameWidth, 114f)
            val left = 360f - HitWord.SIDE - 1.2f * size
            val bottom = HitWord.TOP + letters * HitWord.STEP * size
            assertTrue("$nameWidth $panelHeight $letters", left >= nameWidth || bottom <= panelHeight - 114f)
            assertTrue(bottom <= panelHeight)
        }
    }
}
