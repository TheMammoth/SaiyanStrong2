package com.saiyanstrong.presentation

import com.saiyanstrong.presentation.screens.home.bodyWeightOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyWeightInputTest {
    @Test
    fun `a dot and a comma both work`() {
        assertEquals(102.5, bodyWeightOf("102.5")!!, 1e-9)
        assertEquals(102.5, bodyWeightOf(" 102,5 ")!!, 1e-9)
    }

    @Test
    fun `20 and 400 kg are the limits`() {
        assertEquals(20.0, bodyWeightOf("20")!!, 1e-9)
        assertEquals(400.0, bodyWeightOf("400")!!, 1e-9)
        assertNull(bodyWeightOf("19.9"))
        assertNull(bodyWeightOf("400.1"))
    }

    @Test
    fun `text that is no number`() {
        assertNull(bodyWeightOf(""))
        assertNull(bodyWeightOf("80.5.1"))
    }
}
