package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {
    @Test
    fun `newest keeps the order of the database`() {
        val notes = listOf(Note(1, "b", pinned = true), Note(3, "c"), Note(2, "a"))
        assertEquals(notes, notes.inOrder(SortOrder.NEWEST))
    }

    @Test
    fun `alphabetical ignores case`() {
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), sorted("Date", "cherry", "apple", "Banana"))
    }

    @Test
    fun `alphabetical puts accented letters next to the plain ones`() {
        assertEquals(listOf("eat", "École", "zoo"), sorted("zoo", "École", "eat"))
    }

    @Test
    fun `alphabetical puts the pinned notes first, in alphabetical order too`() {
        val notes = listOf(
            Note(4, "Zoo", pinned = true),
            Note(2, "milk", pinned = true),
            Note(3, "bread"),
            Note(1, "Apple"),
        )
        assertEquals(listOf("milk", "Zoo", "Apple", "bread"), notes.inOrder(SortOrder.A_TO_Z).map { it.text })
    }

    @Test
    fun `notes that differ only by case are the newest first`() {
        val notes = listOf(Note(3, "MILK"), Note(2, "milk"), Note(1, "Milk"))
        assertEquals(notes, notes.inOrder(SortOrder.A_TO_Z))
    }

    private fun sorted(vararg texts: String) =
        texts.map { Note(text = it) }.inOrder(SortOrder.A_TO_Z).map { it.text }
}
