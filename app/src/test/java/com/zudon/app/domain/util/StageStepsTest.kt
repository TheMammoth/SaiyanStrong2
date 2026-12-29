package com.zudon.app.domain.util

import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StageStepsTest {
    @Test
    fun `a higher level than the one shown last is a new level`() {
        assertEquals(StageStep(ZudonStage.HUMAN, ZudonStage.PEAK_HUMAN), stageStep(ZudonStage.HUMAN, ZudonStage.PEAK_HUMAN))
        // Two levels in one workout: one page, from the old body to the newest.
        assertEquals(StageStep(ZudonStage.PEAK_HUMAN, ZudonStage.SUPERHUMAN), stageStep(ZudonStage.PEAK_HUMAN, ZudonStage.SUPERHUMAN))
    }

    @Test
    fun `the same or a lower level shows nothing`() {
        assertNull(stageStep(ZudonStage.TITAN, ZudonStage.TITAN))
        assertNull(stageStep(ZudonStage.TITAN, ZudonStage.SUPERHUMAN)) // workouts deleted
    }

    @Test
    fun `nothing is shown when no level was remembered yet`() {
        assertNull(stageStep(null, ZudonStage.COSMIC))
    }

    @Test
    fun `a name from before the eight levels counts as nothing shown yet`() {
        listOf("SKETCH", "INK", "TONE", "IMPACT", "RED_PRINT", "FULL_COLOUR", "", null).forEach { name ->
            assertNull(name, stageNamed(name))
            assertNull(name, stageStep(stageNamed(name), ZudonStage.COSMIC))
        }
        ZudonStage.entries.forEach { assertEquals(it, stageNamed(it.name)) }
    }

    @Test
    fun `the bubble says what is left to the next body`() {
        assertEquals("1 more and I get abs!", powerBubble(ZudonStage.PEAK_HUMAN.threshold - 1))
        assertEquals("1 more and I turn to stone!", powerBubble(ZudonStage.TITAN.threshold - 1))
        assertEquals("2\u00A0000 more and I turn into stars!", powerBubble(ZudonStage.COSMIC.threshold - 2_000))
    }

    @Test
    fun `at the last level nothing is left`() {
        assertNull(Rank.after(ZudonStage.COSMIC.threshold))
        assertEquals("I'm made of stars. Top that!", powerBubble(ZudonStage.COSMIC.threshold))
    }

    @Test
    fun `power is written with spaces and read as one number`() {
        assertEquals("999", powerText(999))
        assertEquals("1\u00A0000\u00A0000", powerText(1_000_000))
        assertEquals("238000 to go to Superhuman", spokenPower("${powerText(238_000)} to go to Superhuman"))
    }
}
