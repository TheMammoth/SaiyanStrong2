package com.saiyanstrong.presentation.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.saiyanstrong.domain.util.PadCellKind
import com.saiyanstrong.domain.util.PadKey
import com.saiyanstrong.domain.util.PadNumber
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberPadTest {

    private var nowMs = 10_000L
    private val pad = PadState { nowMs }

    private inner class Cell(kind: PadCellKind, isOpenRow: Boolean = true, val then: Cell? = null) : PadTarget {
        override val labels = PadLabels(kind, "2.5", lastKeyOf(kind, isOpenRow), hasRpe = true)
        override var number = PadNumber("100", isSelected = true)
        var lastCount = 0
        override fun onStep(direction: Int) = false
        override fun onStepsDone() = Unit
        override fun onLast() {
            lastCount++
            then?.let(pad::open)
        }
        override fun onRpe() = Unit
    }

    @Test
    fun `the last key says what it does`() {
        assertEquals("Next", lastKeyOf(PadCellKind.KG, isOpenRow = true).label)
        assertEquals("Next", lastKeyOf(PadCellKind.KG, isOpenRow = false).label)
        assertEquals("Tick", lastKeyOf(PadCellKind.REPS, isOpenRow = true).label)
        assertEquals("Done", lastKeyOf(PadCellKind.REPS, isOpenRow = false).label)
    }

    @Test
    fun `a double tap on Next doesn't tick the set`() {
        val reps = Cell(PadCellKind.REPS)
        val kg = Cell(PadCellKind.KG, then = reps)
        pad.open(kg)
        assertTrue(pad.last())
        nowMs += 200
        assertFalse(pad.last())
        assertEquals(0, reps.lastCount)
        nowMs += 400
        assertTrue(pad.last())
        assertEquals(1, reps.lastCount)
    }

    @Test
    fun `keys go to the cell with the cursor, and one that does nothing says so`() {
        val cell = Cell(PadCellKind.REPS)
        assertFalse(pad.press(PadKey.Digit(5)))
        pad.open(cell)
        assertTrue(pad.press(PadKey.Digit(5)))
        assertEquals(PadNumber("5"), cell.number)
        assertFalse(pad.press(PadKey.Point))
        assertEquals(PadNumber("5"), cell.number)
    }

    @Test
    fun `a cell that lost the cursor late doesn't close the pad of the next one`() {
        val first = Cell(PadCellKind.KG)
        val second = Cell(PadCellKind.REPS)
        pad.open(first)
        pad.open(second)
        pad.close(first)
        assertTrue(pad.isOpen)
        pad.close(second)
        assertFalse(pad.isOpen)
    }

    @Test
    fun `holding waits, goes on and stops when it's let go`() {
        val waits = mutableListOf<Long>()
        var steps = 0
        runBlocking {
            try {
                repeatWhileHeld(wait = { waits += it; if (waits.size == 4) throw CancellationException("let go") }) { steps++ }
            } catch (e: CancellationException) {
                // The finger left the key.
            }
        }
        assertEquals(listOf(400L, 100L, 100L, 100L), waits)
        assertEquals(3, steps)
    }

    @Test
    fun `a number from somewhere else is selected, one that was typed isn't`() {
        assertTrue(TextFieldValue("102.5").isWholeSelected)
        assertTrue(TextFieldValue("102.5", TextRange(0, 5)).isWholeSelected)
        assertFalse(PadNumber("102.5").toField().isWholeSelected)
        assertTrue(PadNumber("102.5", isSelected = true).toField().isWholeSelected)
        assertFalse(TextFieldValue("").isWholeSelected)
    }
}
