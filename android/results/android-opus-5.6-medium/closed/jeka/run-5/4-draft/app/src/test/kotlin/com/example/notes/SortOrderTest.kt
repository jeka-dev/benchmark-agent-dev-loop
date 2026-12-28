package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    @Test
    fun `sorts the newest first`() =
        assertEquals(listOf("c", "a", "b"), SortOrder.NEWEST.sorted("b", "a", "c"))

    @Test
    fun `sorts in alphabetical order, ignoring case`() = assertEquals(
        listOf("apple", "Banana", "cherry", "Date"),
        SortOrder.ALPHABETICAL.sorted("Date", "cherry", "apple", "Banana"),
    )

    @Test
    fun `sorts the accented letters with the others`() =
        assertEquals(listOf("date", "Été", "fig"), SortOrder.ALPHABETICAL.sorted("Été", "fig", "date"))

    @Test
    fun `sorts the notes which differ only by case the newest first`() {
        assertEquals(listOf("milk", "Milk", "MILK"), SortOrder.ALPHABETICAL.sorted("MILK", "Milk", "milk"))
        assertEquals(listOf("MILK", "Milk", "milk"), SortOrder.ALPHABETICAL.sorted("milk", "Milk", "MILK"))
    }

    @Test
    fun `puts the pinned notes first, in the same order`() {
        val notes = listOf(
            Note(1, "b"), Note(2, "Z", pinned = true), Note(3, "A"), Note(4, "y", pinned = true), Note(5, "c"),
        )
        assertEquals(listOf("y", "Z", "c", "A", "b"), SortOrder.NEWEST.sort(notes).map { it.text })
        assertEquals(listOf("y", "Z", "A", "b", "c"), SortOrder.ALPHABETICAL.sort(notes).map { it.text })
    }

    /** Sorts notes added in the order of the given texts. */
    private fun SortOrder.sorted(vararg texts: String) =
        sort(texts.mapIndexed { i, text -> Note(i + 1L, text) }).map { it.text }
}
