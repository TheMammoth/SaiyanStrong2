package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The place in the rep and the names under the slider of the two presses. The man himself: [PressManTest]. */
class TurnedManTest {
    private val frames = PressFigure.FRAMES

    @Test fun `only the two presses are shown from 45 degrees`() =
        assertEquals(setOf(LiftType.OVERHEAD_PRESS, LiftType.BENCH), LiftType.entries.filterNot { it.isDrawnFromTheSide }.toSet())

    @Test fun `both ends of the slider are the first frame, the middle is the last one`() {
        assertEquals(listOf(0, 24, 0), listOf(0f, 0.5f, 1f).map { TurnedMan.frameAt(it, frames) })
        assertEquals(12, TurnedMan.frameAt(RepTiming.stillProgress(LiftType.OVERHEAD_PRESS), frames))
        assertEquals(24, TurnedMan.frameAt(RepTiming.stillProgress(LiftType.BENCH), frames))
        (0..100).forEach { assertTrue(TurnedMan.frameAt(it / 100f, frames) in 0 until frames) }
    }

    @Test fun `the names under the slider`() {
        assertEquals(listOf("RACK", "LOCK", "RACK"), TurnedMan.ticks(LiftType.OVERHEAD_PRESS).map { it.label })
        assertEquals(listOf("LOCK", "CHEST", "LOCK"), TurnedMan.ticks(LiftType.BENCH).map { it.label })
    }
}
