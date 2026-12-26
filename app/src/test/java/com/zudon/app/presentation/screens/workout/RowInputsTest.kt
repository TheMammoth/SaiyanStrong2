package com.zudon.app.presentation.screens.workout

import com.zudon.app.util.rest.secondsLeft
import com.zudon.app.domain.model.RowInput
import com.zudon.app.domain.util.PadCellKind
import com.zudon.app.domain.util.PadKey
import com.zudon.app.domain.util.PadNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RowInputsTest {

    private val first = RowId(1, "row 0")

    @Test
    fun `a row as it started takes no place`() {
        val inputs = RowInputs()
        inputs[first] = RowInput(kg = "80")
        inputs[first] = RowInput()
        assertNull(inputs[first])
        assertEquals(emptyMap<RowId, RowInput>(), inputs.all.value)
    }

    @Test
    fun `a ticked row leaves nothing behind, other rows and exercises are left alone`() {
        val second = RowId(1, "row 1")
        val other = RowId(2, "row 0")
        val input = RowInput(kg = "70")
        val inputs = RowInputs().apply { setAll(mapOf(first to input, second to input, other to input)) }
        inputs[first] = null
        assertEquals(mapOf(second to input, other to input), inputs.all.value)
        inputs.forget(1)
        assertEquals(mapOf(other to input), inputs.all.value)
    }

    @Test
    fun `a number typed with the pad is the same with the phone's keyboard`() {
        val start = RowStart(100.0, 5)
        val keys = listOf(PadKey.Digit(1), PadKey.Digit(0), PadKey.Digit(1), PadKey.Point, PadKey.Digit(2), PadKey.Digit(5))
        val typed = keys.fold(PadNumber("100", isSelected = true)) { number, key -> number.press(key, PadCellKind.KG) }
        val inputs = RowInputs()
        inputs[first] = RowInput(kg = typed.text)
        assertEquals("101.25", inputs[first]?.kg)
        assertEquals(101.25, rowValues(start, inputs[first]).kg!!, 0.0)
        // Halfway through a number.
        inputs[first] = RowInput(kg = "102.")
        assertEquals(102.0, rowValues(start, inputs[first]).kg!!, 0.0)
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
