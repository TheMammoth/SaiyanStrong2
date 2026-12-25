package com.saiyanstrong.presentation.screens.workout

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutRestTest {

    private var nowMs = 0L
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val state = MutableStateFlow(ActiveWorkoutUiState())
    private val rest = WorkoutRest(scope, state, playTick = {}, playGong = {}, now = { nowMs })
    private val fourMinutes = RunningRest(exerciseId = 1, endsMs = 240_000, setMs = 5)

    @After
    fun stop() = scope.cancel()

    @Test
    fun `undo of skip goes on with the same end`() {
        rest.start(fourMinutes)
        nowMs = 60_000
        rest.skip()
        assertNull(state.value.rest)
        assertNull(rest.seconds.value)
        assertEquals(SkippedRest(fourMinutes, canUndo = true), state.value.skippedRest)
        nowMs = 65_000
        rest.undoSkip()
        assertEquals(fourMinutes, state.value.rest)
        assertNull(state.value.skippedRest)
        assertEquals(175, rest.seconds.value)
    }

    @Test
    fun `undo after the end does nothing`() {
        rest.start(fourMinutes)
        nowMs = 238_000
        rest.skip()
        nowMs = 240_000
        rest.undoSkip()
        assertNull(state.value.rest)
        assertNull(state.value.skippedRest)
    }

    @Test
    fun `a superset that goes on has nothing to undo`() {
        rest.start(fourMinutes)
        rest.stop()
        assertNull(state.value.rest)
        assertNull(state.value.skippedRest)
    }

    @Test
    fun `unticking a set stops only the rest it started`() {
        rest.start(fourMinutes)
        rest.onUnticked(setMs = 4)
        assertEquals(fourMinutes, state.value.rest)
        rest.onUnticked(setMs = 5)
        assertNull(state.value.rest)
        rest.start(fourMinutes)
        rest.skip()
        rest.onUnticked(setMs = 5)
        assertNull(state.value.skippedRest)
    }

    @Test
    fun `a new rest takes the place of a skipped one`() {
        rest.start(fourMinutes)
        rest.skip()
        val next = RunningRest(1, 300_000, setMs = 6)
        rest.start(next)
        assertEquals(next, state.value.rest)
        assertNull(state.value.skippedRest)
    }

    @Test
    fun `more or less time moves the end, but never under ten seconds`() {
        rest.start(fourMinutes)
        nowMs = 60_000
        rest.adjust(30)
        assertEquals(270_000L, state.value.rest?.endsMs)
        rest.adjust(-600)
        assertEquals(70_000L, state.value.rest?.endsMs)
        assertEquals(5L, state.value.rest?.setMs)
    }

    @Test
    fun `five times to pick from`() {
        assertEquals(listOf(60, 90, 120, 180, 240), restChoices(90))
        assertEquals(listOf(120, 180, 240, 300, 360), restChoices(300))
    }
}
