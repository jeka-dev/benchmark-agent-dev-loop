package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SortOrderTest {

    private fun sorted(order: SortOrder, vararg notes: Note) = notes.toList().sortedFor(order).map { it.id }

    private fun alphabetical(vararg texts: String) =
        texts.mapIndexed { i, text -> Note(i + 1L, text) }.sortedFor(SortOrder.ALPHABETICAL).map { it.text }

    @Test
    fun `switches between the two orders`() {
        assertEquals(SortOrder.ALPHABETICAL, SortOrder.NEWEST.next())
        assertEquals(SortOrder.NEWEST, SortOrder.ALPHABETICAL.next())
    }

    @Test
    fun `alphabetical order ignores the case`() {
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), alphabetical("Date", "cherry", "apple", "Banana"))
    }

    @Test
    fun `alphabetical order puts the accented letters in their place`() {
        assertEquals(listOf("eclair", "École", "zoo"), alphabetical("zoo", "École", "eclair"))
    }

    @Test
    fun `alphabetical order puts the newest first when only the case differs`() {
        assertEquals(listOf(3L, 2L, 1L), sorted(SortOrder.ALPHABETICAL, Note(1, "a"), Note(2, "A"), Note(3, "a")))
    }

    @Test
    fun `the pinned notes come first in both orders, and follow them`() {
        val notes = arrayOf(
            Note(1, "b", pinned = true),
            Note(2, "D"),
            Note(3, "a"),
            Note(4, "C", pinned = true),
        )
        assertEquals(listOf(4L, 1L, 3L, 2L), sorted(SortOrder.NEWEST, *notes))
        assertEquals(listOf(1L, 4L, 3L, 2L), sorted(SortOrder.ALPHABETICAL, *notes))
    }
}
