package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    @Test
    fun `each press switches between the two orders`() {
        assertEquals(SortOrder.ALPHABETICAL, SortOrder.NEWEST.next())
        assertEquals(SortOrder.NEWEST, SortOrder.ALPHABETICAL.next())
    }

    @Test
    fun `newest first`() = check(SortOrder.NEWEST, listOf("b", "C", "a"), "a", "C", "b")

    @Test
    fun `alphabetical, ignoring case`() =
        check(SortOrder.ALPHABETICAL, listOf("banana", "Cherry", "apple", "Date"), "apple", "banana", "Cherry", "Date")

    @Test
    fun `alphabetical, with the accented letters next to the plain ones`() =
        check(SortOrder.ALPHABETICAL, listOf("zoo", "Été", "fig", "east"), "east", "Été", "fig", "zoo")

    @Test
    fun `the notes with the same text, ignoring case, are the newest first`() =
        check(SortOrder.ALPHABETICAL, listOf("Milk", "milk", "MILK", "eggs"), "eggs", "MILK", "milk", "Milk")

    @Test
    fun `the pinned notes come first, in the chosen order too`() {
        val notes = listOf(
            Note(1, "delta", pinned = true),
            Note(2, "alpha"),
            Note(3, "Charlie", pinned = true),
            Note(4, "Bravo"),
            Note(5, "echo", pinned = true),
        )
        assertEquals(listOf(5L, 3L, 1L, 4L, 2L), notes.sortedBy(SortOrder.NEWEST).map { it.id })
        assertEquals(
            listOf("Charlie", "delta", "echo", "alpha", "Bravo"),
            notes.sortedBy(SortOrder.ALPHABETICAL).map { it.text },
        )
    }

    /** @param created the texts, the oldest first */
    private fun check(order: SortOrder, created: List<String>, vararg expected: String) {
        val notes = created.mapIndexed { index, text -> Note(index + 1L, text) }
        assertEquals(expected.toList(), notes.sortedBy(order).map { it.text })
    }
}
