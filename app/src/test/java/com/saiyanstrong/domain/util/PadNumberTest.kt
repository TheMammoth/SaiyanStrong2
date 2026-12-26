package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.util.PadCellKind.KG
import com.saiyanstrong.domain.util.PadCellKind.REPS
import org.junit.Assert.assertEquals
import org.junit.Test

class PadNumberTest {

    /** "d" deletes, "e" empties. */
    private fun PadNumber.type(keys: String, kind: PadCellKind = KG) = keys.fold(this) { number, key ->
        number.press(
            when (key) {
                '.' -> PadKey.Point
                'd' -> PadKey.Delete
                'e' -> PadKey.Empty
                else -> PadKey.Digit(key.digitToInt())
            },
            kind
        )
    }

    private fun selected(text: String) = PadNumber(text, isSelected = true)

    @Test
    fun `the first digit starts a new number, the next ones are added`() {
        assertEquals(PadNumber("8"), selected("102.5").type("8"))
        assertEquals(PadNumber("85"), selected("102.5").type("85"))
        assertEquals(PadNumber("12"), selected("5").type("12", REPS))
        assertEquals(PadNumber("1025"), PadNumber("102").type("5"))
        assertEquals(PadNumber("7"), PadNumber("").type("7"))
    }

    @Test
    fun `kg has at most 4 digits and 2 after the point`() {
        assertEquals("9999.99", PadNumber("").type("99999.999").text)
        val full = PadNumber("1234")
        assertEquals(full, full.type("5"))
        assertEquals(PadNumber("1234.5"), full.type(".5"))
    }

    @Test
    fun `reps have at most 3 digits, no point and no zero in front`() {
        assertEquals("999", PadNumber("").type("9999", REPS).text)
        assertEquals("12", PadNumber("").type("1.2", REPS).text)
        assertEquals("", PadNumber("").type("0", REPS).text)
        assertEquals(selected("5"), selected("5").type("0", REPS))
        assertEquals("10", PadNumber("").type("10", REPS).text)
    }

    @Test
    fun `a zero in front of kg goes away`() {
        assertEquals("0", PadNumber("").type("00").text)
        assertEquals("5", PadNumber("").type("05").text)
        assertEquals("0.5", PadNumber("").type("0.5").text)
    }

    @Test
    fun `the point starts with 0 and comes only once`() {
        assertEquals("0.", selected("80").type(".").text)
        assertEquals("0.", PadNumber("").type(".").text)
        assertEquals("80.2", PadNumber("80").type(".2.").text)
        assertEquals("102,5", PadNumber("102,5").type(".").text)
        assertEquals("102,55", PadNumber("102,5").type("55").text)
    }

    @Test
    fun `delete takes the last digit, or all when it's selected`() {
        assertEquals(PadNumber("102."), PadNumber("102.5").type("d"))
        assertEquals(PadNumber("102"), PadNumber("102.5").type("dd"))
        assertEquals(PadNumber(""), selected("102.5").type("d"))
        assertEquals(PadNumber(""), PadNumber("8").type("dd"))
        assertEquals(PadNumber(""), PadNumber("102.5").type("e"))
    }

    @Test
    fun `an old weight with 3 decimals can only get shorter or new`() {
        val old = PadNumber("66.667")
        assertEquals(old, old.type("1"))
        assertEquals("66.66", old.type("d").text)
        assertEquals("1", selected("66.667").type("1").text)
    }

    @Test
    fun `steps stay between their limits`() {
        assertEquals(105.0, steppedKg(102.5, 1, 2.5), 0.0)
        assertEquals(0.0, steppedKg(1.0, -1, 2.5), 0.0)
        assertEquals(9_998.0, steppedKg(9_998.0, 1, 2.5), 0.0)
        assertEquals(1, steppedReps(1, -1))
        assertEquals(6, steppedReps(5, 1))
        assertEquals(999, steppedReps(999, 1))
    }

    @Test
    fun `a cell that was left shows a whole number again`() {
        assertEquals("102", leftCellText("102.", countsAs = "100"))
        assertEquals("100", leftCellText("", countsAs = "100"))
        assertEquals("", leftCellText("", countsAs = ""))
        assertEquals("102.5", leftCellText("102.5", countsAs = "100"))
    }
}
