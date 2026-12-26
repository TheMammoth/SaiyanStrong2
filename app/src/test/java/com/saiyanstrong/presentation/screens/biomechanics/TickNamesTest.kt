package com.saiyanstrong.presentation.screens.biomechanics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TickNamesTest {

    @Test
    fun `names with room stand on one line, under their points and inside the width`() {
        val places = placeTickNames(listOf(9f, 150f, 291f), listOf(40, 50, 40), totalWidth = 300, gap = 8)
        assertEquals(listOf(TickPlace(0, 0), TickPlace(125, 0), TickPlace(260, 0)), places)
    }

    @Test
    fun `a name that would touch the one before it goes to the second line`() {
        val places = placeTickNames(listOf(9f, 102f, 150f, 291f), listOf(40, 60, 60, 40), totalWidth = 300, gap = 8)
        assertEquals(listOf(0, 0, 1, 0), places.map { it.row })
    }

    @Test
    fun `names never overlap, also with very big text`() {
        val widths = listOf(110, 170, 150, 120, 110)
        val places = placeTickNames(listOf(9f, 100f, 150f, 200f, 291f), widths, totalWidth = 300, gap = 8)
        places.indices.forEach { a ->
            (a + 1 until places.size).filter { places[it].row == places[a].row }.forEach { b ->
                assertTrue(places[b].left >= places[a].left + widths[a] + 8)
            }
        }
    }

    @Test
    fun `no points, no names`() {
        assertEquals(emptyList<TickPlace>(), placeTickNames(emptyList(), emptyList(), totalWidth = 300, gap = 8))
    }
}
