package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    private fun notes(vararg texts: String) = texts.mapIndexed { i, text -> Note(i + 1L, text) }

    private fun List<Note>.texts(order: SortOrder) = sortedBy(order).map { it.text }

    @Test
    fun `newest sorts by age only`() {
        assertEquals(listOf("b", "C", "a"), notes("a", "C", "b").texts(SortOrder.NEWEST))
    }

    @Test
    fun `alphabetical ignores case`() {
        val notes = notes("banana", "Cherry", "apple", "Banjo", "cat")
        assertEquals(listOf("apple", "banana", "Banjo", "cat", "Cherry"), notes.texts(SortOrder.ALPHABETICAL))
    }

    @Test
    fun `alphabetical puts accented letters next to the plain ones`() {
        assertEquals(listOf("eat", "Éclair", "egg", "zoo"), notes("zoo", "egg", "Éclair", "eat").texts(SortOrder.ALPHABETICAL))
    }

    @Test
    fun `alphabetical puts the newest first when only the case differs`() {
        assertEquals(listOf(3L, 2L, 1L), notes("milk", "MILK", "Milk").sortedBy(SortOrder.ALPHABETICAL).map { it.id })
    }

    @Test
    fun `the pinned notes come first, in the chosen order too`() {
        val notes = notes("B", "d", "a", "c").map { it.copy(pinned = it.text in listOf("d", "B")) }
        assertEquals(listOf("d", "B", "c", "a"), notes.texts(SortOrder.NEWEST))
        assertEquals(listOf("B", "d", "a", "c"), notes.texts(SortOrder.ALPHABETICAL))
    }
}
