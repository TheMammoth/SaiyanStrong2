package com.saiyanstrong.presentation.screens.workout

import com.saiyanstrong.domain.model.RowInput
import com.saiyanstrong.domain.model.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RowInputsTest {

    private val first = RowId(1, rowKey(null, 0))
    private val second = RowId(1, rowKey(null, 1))
    private val planned = RowId(1, rowKey(2, 5))
    private val logged = RowInput(kg = "100", reps = "5")

    @Test
    fun `a row as it started takes no place`() {
        val inputs = RowInputs()
        inputs[first] = RowInput(kg = "80")
        inputs[first] = RowInput()
        assertNull(inputs[first])
        assertEquals(emptyMap<RowId, RowInput>(), inputs.all.value)
    }

    @Test
    fun `the next empty row keeps kg and reps, but not RPE, failure and type`() {
        val typed = mapOf(first to RowInput("100", "5", rpe = 9f, isFailure = true, setType = SetType.WARMUP), second to RowInput(kg = "70"))
        assertEquals(mapOf(first to logged), typed.withoutRow(first, freeRowsLeft = 1, logged = logged))
    }

    @Test
    fun `ticking the last empty row leaves nothing behind`() =
        assertEquals(emptyMap<RowId, RowInput>(), mapOf(first to logged).withoutRow(first, freeRowsLeft = 0, logged = logged))

    @Test
    fun `ticking the lower of two rows keeps what is typed in the upper one`() =
        assertEquals(mapOf(first to RowInput(kg = "70")), mapOf(first to RowInput(kg = "70"), second to logged).withoutRow(second, 1, logged))

    @Test
    fun `swiping a row away takes the last one`() =
        assertEquals(mapOf(first to RowInput(kg = "70")), mapOf(first to RowInput(kg = "70"), second to logged).withoutRow(first, 1, null))

    @Test
    fun `a planned row goes alone`() {
        val typed = mapOf(planned to logged, first to RowInput(kg = "70"))
        assertEquals("plan 2", planned.key)
        assertEquals(mapOf(first to RowInput(kg = "70")), typed.withoutRow(planned, freeRowsLeft = 1, logged = logged))
    }

    @Test
    fun `other exercises are left alone`() {
        val other = RowId(2, first.key)
        val inputs = RowInputs().apply { setAll(mapOf(first to logged, other to logged)) }
        inputs.onRowGone(first, 0, logged)
        assertEquals(mapOf(other to logged), inputs.all.value)
        inputs.forget(2)
        assertEquals(emptyMap<RowId, RowInput>(), inputs.all.value)
    }

    @Test
    fun `the rest is rounded up and never under zero`() {
        assertEquals(90, secondsLeft(endsMs = 90_000, nowMs = 0))
        assertEquals(90, secondsLeft(endsMs = 90_000, nowMs = 999))
        assertEquals(89, secondsLeft(endsMs = 90_000, nowMs = 1_000))
        assertEquals(1, secondsLeft(endsMs = 90_000, nowMs = 89_999))
        assertEquals(0, secondsLeft(endsMs = 90_000, nowMs = 90_000))
        assertEquals(0, secondsLeft(endsMs = 90_000, nowMs = 200_000))
    }
}
