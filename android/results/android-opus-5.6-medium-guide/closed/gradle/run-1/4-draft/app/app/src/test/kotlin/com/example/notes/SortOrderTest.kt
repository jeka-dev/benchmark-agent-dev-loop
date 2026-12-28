package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {
    private fun SortOrder.sorted(vararg notes: Note) = sort(notes.toList()).map { it.text }

    @Test
    fun `newest sorts by age, the pinned notes first`() {
        assertEquals(
            listOf("B", "A", "D", "C"),
            SortOrder.NEWEST.sorted(
                Note(1, "A", pinned = true),
                Note(2, "C"),
                Note(3, "B", pinned = true),
                Note(4, "D"),
            ),
        )
    }

    @Test
    fun `alphabetical ignores case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            SortOrder.ALPHABETICAL.sorted(
                Note(1, "cherry"), Note(2, "Banana"), Note(3, "Date"), Note(4, "apple"),
            ),
        )
    }

    @Test
    fun `alphabetical puts the pinned notes first, in alphabetical order too`() {
        assertEquals(
            listOf("x", "Y", "a", "B"),
            SortOrder.ALPHABETICAL.sorted(
                Note(1, "x", pinned = true),
                Note(2, "a"),
                Note(3, "Y", pinned = true),
                Note(4, "B"),
            ),
        )
    }

    @Test
    fun `alphabetical puts accented letters next to the plain ones`() {
        assertEquals(
            listOf("Eclair", "Émile", "Zoo"),
            SortOrder.ALPHABETICAL.sorted(Note(1, "Zoo"), Note(2, "Émile"), Note(3, "Eclair")),
        )
    }

    @Test
    fun `alphabetical puts the newest first among texts that differ only by case`() {
        assertEquals(
            listOf("milk", "MILK", "Milk"),
            SortOrder.ALPHABETICAL.sorted(Note(1, "Milk"), Note(3, "milk"), Note(2, "MILK")),
        )
    }
}
