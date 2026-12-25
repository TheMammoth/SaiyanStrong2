package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.SaiyanStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StageStepsTest {
    @Test
    fun `a higher stage than the one shown last is a new stage`() {
        assertEquals(StageStep(SaiyanStage.BASE, SaiyanStage.SSJ1), stageStep(SaiyanStage.BASE, SaiyanStage.SSJ1))
        // Two stages in one workout: one page, from the old drawing to the newest.
        assertEquals(StageStep(SaiyanStage.SSJ1, SaiyanStage.SSJ3), stageStep(SaiyanStage.SSJ1, SaiyanStage.SSJ3))
    }

    @Test
    fun `the same or a lower stage shows nothing`() {
        assertNull(stageStep(SaiyanStage.SSJ2, SaiyanStage.SSJ2))
        assertNull(stageStep(SaiyanStage.SSJ2, SaiyanStage.SSJ1)) // workouts deleted
    }

    @Test
    fun `nothing is shown when no stage was remembered yet`() {
        assertNull(stageStep(null, SaiyanStage.ULTRA))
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
