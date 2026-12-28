package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    @Test
    fun `alphabetical order ignores case`() =
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), alphabetical("Date", "cherry", "apple", "Banana"))

    @Test
    fun `alphabetical order puts accented letters with the others`() =
        assertEquals(listOf("Eta", "Été", "etude", "Zoo"), alphabetical("Zoo", "etude", "Été", "Eta"))

    @Test
    fun `the newest is first among the same texts`() {
        val notes = listOf(Note(1, "same"), Note(3, "same"), Note(2, "SAME"))
        assertEquals(listOf(3L, 2L, 1L), notes.sortedIn(SortOrder.ALPHABETICAL).map { it.id })
    }

    @Test
    fun `the pinned notes are first, in the chosen order too`() {
        val notes = listOf(
            Note(1, "b"), Note(2, "Z", pinned = true), Note(3, "C"), Note(4, "y", pinned = true), Note(5, "a"),
            Note(6, "X", pinned = true),
        )
        assertEquals(listOf("X", "y", "Z", "a", "b", "C"), notes.sortedIn(SortOrder.ALPHABETICAL).map { it.text })
        assertEquals(listOf("X", "y", "Z", "a", "C", "b"), notes.sortedIn(SortOrder.NEWEST).map { it.text })
    }

    @Test
    fun `an absent or unknown choice is the newest first`() {
        assertEquals(SortOrder.NEWEST, SortOrder.ofKey(null))
        assertEquals(SortOrder.NEWEST, SortOrder.ofKey("other"))
        SortOrder.entries.forEach { assertEquals(it, SortOrder.ofKey(it.key)) }
    }

    private fun alphabetical(vararg texts: String) =
        texts.mapIndexed { i, text -> Note(i + 1L, text) }.sortedIn(SortOrder.ALPHABETICAL).map { it.text }
}
