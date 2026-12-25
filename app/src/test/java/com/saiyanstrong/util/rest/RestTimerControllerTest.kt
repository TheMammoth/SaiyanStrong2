package com.saiyanstrong.util.rest

import com.saiyanstrong.domain.model.DraftRest
import com.saiyanstrong.domain.model.RunningRest
import com.saiyanstrong.domain.model.SkippedRest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestTimerControllerTest {

    private var nowMs = 0L
    private var starts = 0
    private val saved = mutableListOf<DraftRest?>()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val rest = RestTimerController(scope, playTick = {}, sayGo = {}, keepRunning = { starts++ }, save = { saved += it }, now = { nowMs })
    private val fourMinutes = RunningRest(exerciseId = 1, endsMs = 240_000, setMs = 5, totalSec = 240)

    @After
    fun stop() = scope.cancel()

    @Test
    fun `undo of skip goes on with the same end`() {
        rest.start(fourMinutes)
        nowMs = 60_000
        rest.skip()
        assertNull(rest.seconds.value)
        assertEquals(RestState(skipped = SkippedRest(fourMinutes, canUndo = true)), rest.state.value)
        nowMs = 65_000
        rest.undoSkip()
        assertEquals(RestState(fourMinutes), rest.state.value)
        assertEquals(175, rest.seconds.value)
    }

    @Test
    fun `undo after the end does nothing`() {
        rest.start(fourMinutes)
        nowMs = 238_000
        rest.skip()
        nowMs = 240_000
        rest.undoSkip()
        assertEquals(RestState(), rest.state.value)
    }

    @Test
    fun `a superset that goes on has nothing to undo`() {
        rest.start(fourMinutes)
        rest.stop()
        assertEquals(RestState(), rest.state.value)
    }

    @Test
    fun `unticking a set stops only the rest it started`() {
        rest.start(fourMinutes)
        rest.onUnticked(setMs = 4)
        assertEquals(fourMinutes, rest.state.value.rest)
        rest.onUnticked(setMs = 5)
        assertNull(rest.state.value.rest)
        rest.start(fourMinutes)
        rest.skip()
        rest.onUnticked(setMs = 5)
        assertNull(rest.state.value.skipped)
    }

    @Test
    fun `a new rest takes the place of a skipped one`() {
        rest.start(fourMinutes)
        rest.skip()
        val next = RunningRest(1, 300_000, setMs = 6)
        rest.start(next)
        assertEquals(RestState(next), rest.state.value)
    }

    @Test
    fun `more or less time moves the end, but never under ten seconds`() {
        rest.start(fourMinutes)
        nowMs = 60_000
        rest.adjust(30)
        assertEquals(fourMinutes.copy(endsMs = 270_000), rest.state.value.rest)
        rest.adjust(-600)
        assertEquals(fourMinutes.copy(endsMs = 70_000), rest.state.value.rest)
    }

    @Test
    fun `just after the end more time starts a new rest, less time does nothing`() {
        nowMs = 240_000
        rest.start(fourMinutes) // over at once
        assertEquals(RestState(isOver = true, ended = fourMinutes), rest.state.value)
        rest.adjust(-30)
        assertEquals(fourMinutes, rest.state.value.ended)
        rest.adjust(30)
        assertEquals(RestState(RunningRest(1, 270_000, setMs = 5, totalSec = 30)), rest.state.value)
    }

    @Test
    fun `a rest that ended long ago makes no noise and is gone`() {
        nowMs = 400_000
        rest.start(fourMinutes)
        assertEquals(RestState(), rest.state.value)
    }

    @Test
    fun `after the app was closed the rest goes on with the time that is left`() {
        nowMs = 100_000
        rest.resume(DraftRest(1, 240_000, setMs = 5, totalSec = 240, next = "Next: Row"))
        assertEquals(fourMinutes, rest.state.value.rest)
        assertEquals(140, rest.seconds.value)
        assertEquals("Next: Row", rest.next.value)
        assertEquals(1, starts)
    }

    @Test
    fun `a saved rest without its length counts from now, one that is over doesn't come back`() {
        nowMs = 100_000
        rest.resume(DraftRest(1, 100_000))
        assertNull(rest.state.value.rest)
        rest.resume(DraftRest(1, 240_000))
        assertEquals(140, rest.state.value.rest?.totalSec)
    }

    @Test
    fun `resume never changes a rest that is running or was just skipped`() {
        rest.start(fourMinutes)
        rest.resume(DraftRest(2, 500_000))
        assertEquals(fourMinutes, rest.state.value.rest)
        rest.skip()
        rest.resume(DraftRest(1, 240_000))
        assertNull(rest.state.value.rest)
    }

    @Test
    fun `every change is saved, but not that nothing runs at the start`() {
        assertEquals(emptyList<DraftRest?>(), saved)
        rest.start(fourMinutes)
        rest.showNext("Next: Row")
        rest.adjust(30)
        rest.skip()
        assertEquals(listOf(240_000L, 240_000L, 270_000L, null), saved.map { it?.endsMs })
        assertEquals("Next: Row", saved[1]?.next)
    }
}
