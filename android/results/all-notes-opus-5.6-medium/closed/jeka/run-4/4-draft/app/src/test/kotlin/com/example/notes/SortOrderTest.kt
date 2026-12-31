package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    @Test
    fun `newest gives the pinned notes first, the newest first in each group`() {
        val notes = listOf(Note(1, "a", pinned = true), Note(2, "b"), Note(3, "c", pinned = true), Note(4, "d"))
        assertEquals(listOf("c", "a", "d", "b"), SortOrder.NEWEST.texts(notes))
    }

    @Test
    fun `alphabetical ignores the case`() {
        val notes = notes("banana", "Cherry", "apple", "Banana split", "Apricot")
        assertEquals(
            listOf("apple", "Apricot", "banana", "Banana split", "Cherry"),
            SortOrder.ALPHABETICAL.texts(notes),
        )
    }

    @Test
    fun `alphabetical gives the pinned notes first, in alphabetical order too`() {
        val notes = listOf(
            Note(1, "banana"), Note(2, "Zoo", pinned = true), Note(3, "Apple"), Note(4, "milk", pinned = true),
        )
        assertEquals(listOf("milk", "Zoo", "Apple", "banana"), SortOrder.ALPHABETICAL.texts(notes))
    }

    @Test
    fun `alphabetical puts the accented letters with the others`() {
        assertEquals(listOf("Date", "École", "Fig"), SortOrder.ALPHABETICAL.texts(notes("Fig", "École", "Date")))
    }

    @Test
    fun `alphabetical gives the newest first when only the case differs`() {
        assertEquals(listOf("MILK", "milk", "Milk"), SortOrder.ALPHABETICAL.texts(notes("Milk", "milk", "MILK")))
    }

    private fun notes(vararg texts: String) = texts.mapIndexed { i, text -> Note(i + 1L, text) }

    private fun SortOrder.texts(notes: List<Note>) = sort(notes).map { it.text }
}
