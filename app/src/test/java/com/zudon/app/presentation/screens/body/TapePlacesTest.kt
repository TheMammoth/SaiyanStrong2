package com.zudon.app.presentation.screens.body

import com.zudon.app.domain.util.BodyField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TapePlacesTest {
    @Test fun `every length has a drawing, the bodyweight has none`() {
        val lengths = BodyField.entries.filter { it.unit == "cm" }
        assertEquals(12, lengths.size)
        lengths.forEach { assertNotNull(it.name, tapePlaceOf(it)) }
        assertNull(tapePlaceOf(BodyField.BODYWEIGHT))
    }
}
