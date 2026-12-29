package com.zudon.app.domain.util

import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.usecase.CalculatePowerLevelUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RanksTest {
    private val calculate = CalculatePowerLevelUseCase()

    @Test
    fun `the limits go up everywhere, and there are three ranks but one for Cosmic`() {
        Rank.all.zipWithNext { rank, next -> assertTrue("${rank.key} ${next.key}", rank.threshold < next.threshold) }
        assertEquals(22, Rank.all.size)
        ZudonStage.entries.forEach { stage ->
            assertEquals(if (stage == ZudonStage.COSMIC) 1 else 3, stage.ranks.size)
            assertEquals(stage.threshold, stage.ranks.first().threshold)
        }
    }

    @Test
    fun `the rank at every limit, one below and one above`() = Rank.all.forEachIndexed { index, rank ->
        assertEquals(rank, calculate.getPowerLevel(rank.threshold).rank)
        assertEquals(rank, calculate.getPowerLevel(rank.threshold + 1).rank)
        assertEquals(0f, calculate.getPowerLevel(rank.threshold).progressToNext.takeIf { rank != Rank.all.last() } ?: 0f, 0f)
        if (index > 0) {
            val below = calculate.getPowerLevel(rank.threshold - 1)
            assertEquals(Rank.all[index - 1], below.rank)
            assertTrue(below.progressToNext > 0.99f)
        }
    }

    @Test
    fun `the names`() {
        assertEquals(listOf("Titan I", "Titan II", "Titan III"), ZudonStage.TITAN.ranks.map { it.label })
        assertEquals("Peak human II", ZudonStage.PEAK_HUMAN.ranks[1].label)
        assertEquals("Cosmic", ZudonStage.COSMIC.ranks.single().label)
        Rank.all.forEach { assertEquals(it, Rank.ofKey(it.key)) }
        assertNull(Rank.ofKey(null))
        assertNull(Rank.ofKey("TITAN_4"))
    }

    @Test
    fun `after III comes the next level, after Cosmic nothing`() {
        assertEquals(ZudonStage.TITAN.ranks[1], Rank.after(ZudonStage.TITAN.threshold))
        assertEquals(ZudonStage.MYTHIC.ranks.first(), Rank.after(ZudonStage.TITAN.ranks.last().threshold))
        assertNull(Rank.after(ZudonStage.COSMIC.threshold))
        assertEquals(1f, calculate.getPowerLevel(ZudonStage.COSMIC.threshold + 5).progressToNext, 0f)
    }

    @Test
    fun `the line and the bubble`() {
        assertEquals("1 to Titan III", powerLeft(ZudonStage.TITAN.ranks[2].threshold - 1))
        assertEquals("2\u00A0000 to Cosmic", powerLeft(ZudonStage.COSMIC.threshold - 2_000))
        assertEquals("You are at the top.", powerLeft(ZudonStage.COSMIC.threshold))
        assertEquals("1 more and I get another plate!", powerBubble(ZudonStage.TITAN.ranks[1].threshold - 1))
        assertEquals("1 more and I turn to gold!", powerBubble(ZudonStage.MYTHIC.threshold - 1))
    }

    @Test
    fun `which rank has a panel`() {
        val (one, two, three) = ZudonStage.TITAN.ranks
        val titan = ZudonStage.TITAN
        assertEquals(two, rankStep(one, titan, two))
        assertEquals(three, rankStep(one, titan, three)) // two at once: the highest
        assertNull(rankStep(null, null, two)) // the first start
        assertNull(rankStep(two, titan, two))
        assertNull(rankStep(three, titan, one)) // workouts deleted
        assertNull(rankStep(ZudonStage.SUPERHUMAN.ranks.last(), titan, two)) // a new level has its page
    }
}
