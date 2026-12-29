package com.zudon.app.domain.util

import com.zudon.app.domain.model.ZudonStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RankHitTest {
    private val hits = ZudonStage.entries.map(::rankHitOf)

    @Test
    fun `before the hit only the plates move`() = hits.forEach { hit ->
        assertNull(hit.plateWay(0f))
        assertEquals(1f, hit.plateWay(RANK_HIT_S - 0.159f)!!, 0.01f)
        assertEquals(0f, hit.plateWay(RANK_HIT_S - 0.0001f)!!, 0.01f)
        val before = RANK_HIT_S - 0.01f
        assertFalse(hit.isOn(before))
        assertEquals(0f, hit.shakeXDp(before), 0f)
        assertEquals(0f, hit.dipYDp(before), 0f)
        assertNull(hit.starAge(before))
        assertEquals(1f, hit.nameScale(before), 0f)
    }

    @Test
    fun `at the hit the plates are on, the stars start and the name is big`() = hits.forEach { hit ->
        assertTrue(hit.isOn(RANK_HIT_S))
        assertNull(hit.plateWay(RANK_HIT_S))
        assertEquals(0f, hit.starAge(RANK_HIT_S)!!, 0f)
        assertEquals(NAME_JUMP, hit.nameScale(RANK_HIT_S), 0f)
        assertNotNull(hit.starAge(RANK_HIT_S + 0.1f))
        assertEquals(hit.dipDp, hit.dipYDp(RANK_HIT_S + 0.11f), 0.05f)
    }

    /** Also the picture without movement: it's the one of the end. */
    @Test
    fun `at the end nothing moves`() = hits.forEach { hit ->
        assertTrue(hit.isOn(RANK_END_S))
        assertNull(hit.plateWay(RANK_END_S))
        assertNull(hit.starAge(RANK_END_S))
        assertEquals(0f, hit.shakeXDp(RANK_END_S), 0f)
        assertEquals(0f, hit.dipYDp(RANK_END_S), 0f)
        assertEquals(1f, hit.nameScale(RANK_END_S), 0f)
    }

    @Test
    fun `the higher the level the harder the hit, and the sound hits with the picture`() {
        hits.dropLast(1).zipWithNext { hit, next ->
            assertTrue(next.shakeDp > hit.shakeDp && next.dipDp > hit.dipDp && next.starPoints > hit.starPoints)
        }
        assertEquals(RANK_HIT_S, PLATE_SOUND_START_S + PLATE_SOUND_HIT_MS / 1000f, 1e-6f)
        assertTrue(PLATE_SOUND_START_S > 0)
    }

    @Test
    fun `the panel fits on its side, and the name stays in it`() {
        assertEquals(190f, rankPanelHeightDp(360f, 800f, 0f), 0f)
        assertEquals(216f, rankPanelHeightDp(800f, 360f, 0f), 0.01f)
        assertEquals(210f, rankPanelHeightDp(360f, 800f, 20f), 0f)
        assertEquals(1f, rankNameShrink(100f, 20f, 360f, 8f), 0f)
        val shrink = rankNameShrink(400f, 20f, 320f, 8f)
        assertTrue((400f * shrink + 20f) * NAME_JUMP <= 320f - 16f + 0.01f)
    }
}
