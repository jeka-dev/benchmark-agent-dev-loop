package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    private fun notes(vararg texts: String, pinned: Boolean = false, firstId: Long = 100) =
        texts.mapIndexed { i, text -> Note(firstId - i, text, pinned) }

    private fun List<Note>.sortedTexts(order: SortOrder) = sortedFor(order).map { it.text }

    @Test
    fun `newest keeps the order of the database`() {
        val notes = notes("b", "C", "a")
        assertEquals(notes, notes.sortedFor(SortOrder.NEWEST))
    }

    @Test
    fun `A-Z ignores case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            notes("Date", "cherry", "apple", "Banana").sortedTexts(SortOrder.A_TO_Z),
        )
    }

    @Test
    fun `A-Z puts accented letters next to the plain ones`() {
        assertEquals(
            listOf("Eclair", "éclair", "fig", "Zoo"),
            notes("Zoo", "éclair", "fig", "Eclair").sortedTexts(SortOrder.A_TO_Z),
        )
    }

    @Test
    fun `A-Z keeps the newest first among texts that only differ by case`() {
        val notes = notes("milk", "Milk", "MILK", "milk")
        assertEquals(notes, notes.sortedFor(SortOrder.A_TO_Z))
    }

    @Test
    fun `A-Z sorts the pinned notes, then the others`() {
        val notes = notes("Zoo", "yak", pinned = true) + notes("b", "A", firstId = 50)
        assertEquals(listOf("yak", "Zoo", "A", "b"), notes.sortedTexts(SortOrder.A_TO_Z))
    }
}
