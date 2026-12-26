package com.zudon.app.domain.util

import com.zudon.app.domain.model.ZudonStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StageStepsTest {
    @Test
    fun `a higher stage than the one shown last is a new stage`() {
        assertEquals(StageStep(ZudonStage.SKETCH, ZudonStage.INK), stageStep(ZudonStage.SKETCH, ZudonStage.INK))
        // Two stages in one workout: one page, from the old drawing to the newest.
        assertEquals(StageStep(ZudonStage.INK, ZudonStage.IMPACT), stageStep(ZudonStage.INK, ZudonStage.IMPACT))
    }

    @Test
    fun `the same or a lower stage shows nothing`() {
        assertNull(stageStep(ZudonStage.TONE, ZudonStage.TONE))
        assertNull(stageStep(ZudonStage.TONE, ZudonStage.INK)) // workouts deleted
    }

    @Test
    fun `nothing is shown when no stage was remembered yet`() {
        assertNull(stageStep(null, ZudonStage.FULL_COLOUR))
    }

    @Test
    fun `the bubble says what is left to the next stage`() {
        assertEquals("${"%,d".format(7_520)} more and I get inked!", powerBubble(12_480))
        assertEquals("${"%,d".format(30_000)} more and I get my dots!", powerBubble(20_000))
        assertEquals("1 more and I get full colour!", powerBubble(749_999))
    }

    @Test
    fun `at the last stage nothing is left`() {
        assertNull(nextStage(750_000))
        assertEquals("I'm finished. You're not!", powerBubble(750_000))
    }
}
