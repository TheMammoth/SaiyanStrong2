package com.zudon.app.presentation.components

import com.zudon.app.domain.util.Animal
import com.zudon.app.domain.util.LiftedAnimal
import com.zudon.app.util.HeightFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimalCardTest {
    /** Number and unit are never on two lines: there is a hard space between them. */
    private fun height(metres: Double) = HeightFormatter.format(metres).also { assertTrue(' ' !in it) }.replace('\u00A0', ' ')

    @Test fun `under a metre in steps of 5 cm, then with one decimal`() {
        assertEquals("50 cm", height(0.5))
        assertEquals("80 cm", height(0.81))
        assertEquals("95 cm", height(0.95))
        assertEquals("1 m", height(0.98))
        assertEquals("1 m", height(1.0))
        assertEquals("1.2 m", height(1.24))
        assertEquals("4 m", height(4.0))
        assertEquals("12.3 m", height(12.34))
    }

    @Test fun `the three lines and the sentence for the screen reader`() {
        val lifted = LiftedAnimal(Animal.GIRAFFE, heightM = 1.2317, kilojoules = 14.5, isEstimated = true)
        fun String.plain() = replace('\u00A0', ' ')
        assertEquals("Your work: ≈ 14.5 kJ", lifted.workLine().plain())
        assertEquals("You lifted a giraffe 1.2 m into the air.", lifted.title().plain())
        assertEquals("For a giraffe of 1 200 kg.", lifted.weightLine().plain())
        assertEquals("Your work of about 14.5 kJ lifted a giraffe of 1200 kg 1.2 m into the air.", lifted.spoken())
    }

    @Test fun `every animal has a drawing`() = Animal.entries.forEach { assertTrue(drawingOf(it).body.isNotEmpty()) }
}
