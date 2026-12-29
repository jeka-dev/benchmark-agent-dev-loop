package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {
    @Test
    fun `newest sorts by age, the pinned notes first`() {
        val notes = notes("b", "*a", "c", "*d")
        assertEquals(listOf("*d", "*a", "c", "b"), sorted(SortOrder.NEWEST, notes))
    }

    @Test
    fun `A-Z ignores the case`() {
        val notes = notes("banana", "Cherry", "apple", "Banoffee", "Apricot")
        assertEquals(listOf("apple", "Apricot", "banana", "Banoffee", "Cherry"), sorted(SortOrder.A_TO_Z, notes))
    }

    @Test
    fun `A-Z sorts the pinned notes first, then the others`() {
        val notes = notes("b", "*Z", "A", "*y")
        assertEquals(listOf("*y", "*Z", "A", "b"), sorted(SortOrder.A_TO_Z, notes))
    }

    @Test
    fun `A-Z puts the accented letters next to the plain ones`() {
        assertEquals(listOf("Eclair", "Été", "Fig"), sorted(SortOrder.A_TO_Z, notes("Fig", "Été", "Eclair")))
    }

    @Test
    fun `A-Z puts the newest first among the notes that differ only by case`() {
        assertEquals(listOf("MILK", "Milk", "milk"), sorted(SortOrder.A_TO_Z, notes("milk", "Milk", "MILK")))
    }

    /** From the oldest to the newest; a star marks a pinned note. */
    private fun notes(vararg texts: String) =
        texts.mapIndexed { i, it -> Note(id = i + 1L, text = it.removePrefix("*"), pinned = it.startsWith("*")) }

    private fun sorted(order: SortOrder, notes: List<Note>) =
        order.sort(notes).map { if (it.pinned) "*${it.text}" else it.text }
}
