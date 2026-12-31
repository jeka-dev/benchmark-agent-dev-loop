package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    @Test
    fun `switches between the two orders`() {
        assertEquals(SortOrder.ALPHABETICAL, SortOrder.NEWEST.next())
        assertEquals(SortOrder.NEWEST, SortOrder.ALPHABETICAL.next())
    }

    @Test
    fun `alphabetical ignores case`() =
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), sorted("Date", "apple", "cherry", "Banana"))

    @Test
    fun `alphabetical puts accented letters next to the plain ones`() =
        assertEquals(listOf("eat", "Éclair", "fish"), sorted("fish", "Éclair", "eat"))

    @Test
    fun `alphabetical puts the newest first when only the case differs`() =
        assertEquals(listOf("MILK", "milk", "Milk"), sorted("Milk", "milk", "MILK"))

    @Test
    fun `pinned notes come first in both orders`() {
        val notes = listOf(
            Note(1, "b", pinned = true), Note(2, "D"), Note(3, "A", pinned = true), Note(4, "c"), Note(5, "e"),
            Note(6, "a2", pinned = true),
        )
        assertEquals(listOf("a2", "A", "b", "e", "c", "D"), SortOrder.NEWEST.sort(notes).map { it.text })
        assertEquals(listOf("A", "a2", "b", "c", "D", "e"), SortOrder.ALPHABETICAL.sort(notes).map { it.text })
    }

    private fun sorted(vararg texts: String) =
        SortOrder.ALPHABETICAL.sort(texts.mapIndexed { i, text -> Note(i + 1L, text) }).map { it.text }
}
