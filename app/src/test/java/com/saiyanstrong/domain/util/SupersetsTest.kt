package com.saiyanstrong.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupersetsTest {

    private data class Item(val name: String, val group: Int? = null)

    private val supersets = Supersets<Item>({ it.group }, { item, group -> item.copy(group = group) })

    /** "A B1 C1" = A alone, B and C in superset 1. */
    private fun list(text: String) = text.split(' ').map { Item(it.take(1), it.drop(1).toIntOrNull()) }
    private fun text(items: List<Item>) = items.joinToString(" ") { it.name + (it.group ?: "") }

    @Test
    fun `linking joins neighbours, and a third can be added`() {
        val pair = supersets.linkWithNext(list("A B C"), 0)
        assertEquals("A1 B1 C", text(pair))
        assertEquals("A1 B1 C1", text(supersets.linkWithNext(pair, 1)))
        assertEquals("A B C", text(supersets.linkWithNext(list("A B C"), 2)))
    }

    @Test
    fun `a superset moves as one`() {
        assertEquals("B1 C1 A", text(supersets.move(list("A B1 C1"), 2, -1)))
        assertEquals("B1 C1 A", text(supersets.move(list("A B1 C1"), 0, 1)))
        assertEquals("A B C", text(supersets.move(list("A B C"), 0, -1)))
    }

    @Test
    fun `unlinking keeps the others together`() {
        assertEquals("A B", text(supersets.unlink(list("A1 B1"), 1)))
        assertEquals("A B1 C1", text(supersets.unlink(list("A1 B1 C1"), 0)))
        assertEquals("A1 C1 B", text(supersets.unlink(list("A1 B1 C1"), 1)))
    }

    @Test
    fun `a superset with one exercise left is no superset`() {
        assertEquals("A B1 C1", text(supersets.clean(list("A1 B2 C2"))))
    }

    @Test
    fun `options follow the place in the list`() {
        val items = list("A1 B1 C")
        assertEquals(Supersets.Options(canMoveUp = false, canMoveDown = true, canLinkNext = false, isLinked = true), supersets.optionsAt(items, 0))
        assertTrue(supersets.optionsAt(items, 1).canLinkNext)
        assertFalse(supersets.optionsAt(items, 2).canLinkNext)
        assertFalse(supersets.optionsAt(items, 2).canMoveDown)
    }
}
