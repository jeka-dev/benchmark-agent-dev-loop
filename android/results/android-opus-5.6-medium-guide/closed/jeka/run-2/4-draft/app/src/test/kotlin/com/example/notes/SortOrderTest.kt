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
    fun `newest first, the pinned ones before`() {
        assertEquals(listOf(4L, 1L, 5L, 3L, 2L), sort(SortOrder.NEWEST, "a", "b", "c", "d", "e", pinned = setOf(1, 4)))
    }

    @Test
    fun `alphabetical, ignoring case`() {
        assertEquals(listOf(2L, 4L, 1L, 3L), sort(SortOrder.ALPHABETICAL, "cherry", "apple", "Date", "Banana"))
    }

    @Test
    fun `alphabetical, the pinned ones before, in alphabetical order too`() {
        assertEquals(
            listOf(3L, 1L, 4L, 2L),
            sort(SortOrder.ALPHABETICAL, "zebra", "Bear", "Yak", "ant", pinned = setOf(1, 3)),
        )
    }

    @Test
    fun `alphabetical, an accented letter goes with its base letter`() {
        assertEquals(listOf(3L, 2L, 1L), sort(SortOrder.ALPHABETICAL, "Zoo", "Éclair", "eat"))
    }

    @Test
    fun `alphabetical, the newest first when only the case differs`() {
        assertEquals(listOf(3L, 2L, 1L), sort(SortOrder.ALPHABETICAL, "milk", "Milk", "milk"))
    }

    /** The ids of the notes once sorted, given their texts from the id 1. */
    private fun sort(order: SortOrder, vararg texts: String, pinned: Set<Long> = emptySet()) =
        texts.mapIndexed { i, text -> Note(i + 1L, text, i + 1L in pinned) }.sortedBy(order).map { it.id }
}
