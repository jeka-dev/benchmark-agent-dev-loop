package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    @Test
    fun `newest first, the pinned notes before the others`() {
        val notes = listOf(note(1, "b", pinned = true), note(2, "a"), note(3, "d", pinned = true), note(4, "c"))
        assertEquals(listOf("d", "b", "c", "a"), notes.sortedBy(SortOrder.NEWEST).map { it.text })
    }

    @Test
    fun `alphabetical, the pinned notes before the others`() {
        val notes = listOf(note(1, "d", pinned = true), note(2, "c"), note(3, "b", pinned = true), note(4, "a"))
        assertEquals(listOf("b", "d", "a", "c"), notes.sortedBy(SortOrder.ALPHABETICAL).map { it.text })
    }

    @Test
    fun `alphabetical ignores the case`() {
        val notes = listOf(note(1, "cherry"), note(2, "Banana"), note(3, "apple"), note(4, "Date"))
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            notes.sortedBy(SortOrder.ALPHABETICAL).map { it.text },
        )
    }

    @Test
    fun `alphabetical gives the newest first when only the case differs`() {
        val notes = listOf(note(1, "milk"), note(3, "milk"), note(2, "MILK"))
        assertEquals(listOf(3L, 2L, 1L), notes.sortedBy(SortOrder.ALPHABETICAL).map { it.id })
    }

    @Test
    fun `alphabetical puts the accented letters next to the plain ones`() {
        val notes = listOf(note(1, "Zoo"), note(2, "\u00c9clair"), note(3, "Fig"), note(4, "Date"))
        assertEquals(
            listOf("Date", "\u00c9clair", "Fig", "Zoo"),
            notes.sortedBy(SortOrder.ALPHABETICAL).map { it.text },
        )
    }

    private fun note(id: Long, text: String, pinned: Boolean = false) = Note(id, text, pinned)
}
