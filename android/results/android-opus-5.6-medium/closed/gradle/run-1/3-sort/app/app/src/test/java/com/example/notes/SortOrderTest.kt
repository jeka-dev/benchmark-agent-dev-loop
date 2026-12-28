package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {
    private fun SortOrder.ids(vararg notes: Note) = sort(notes.toList()).map { it.id }

    private fun SortOrder.texts(vararg texts: String) =
        sort(texts.mapIndexed { i, text -> Note(i + 1L, text) }).map { it.text }

    @Test
    fun `each order switches to the other`() {
        assertEquals(SortOrder.ALPHABETICAL, SortOrder.NEWEST.next)
        assertEquals(SortOrder.NEWEST, SortOrder.ALPHABETICAL.next)
    }

    @Test
    fun `newest puts the pinned notes first, the newest first in each group`() {
        val ids = SortOrder.NEWEST.ids(
            Note(1, "a", pinned = true), Note(2, "b"), Note(3, "c", pinned = true), Note(4, "d"),
        )
        assertEquals(listOf(3L, 1L, 4L, 2L), ids)
    }

    @Test
    fun `alphabetical puts the pinned notes first, alphabetically in each group`() {
        val ids = SortOrder.ALPHABETICAL.ids(
            Note(1, "b"), Note(2, "Z", pinned = true), Note(3, "A"), Note(4, "y", pinned = true),
        )
        assertEquals(listOf(4L, 2L, 3L, 1L), ids)
    }

    @Test
    fun `alphabetical ignores case`() {
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), SortOrder.ALPHABETICAL.texts("Date", "cherry", "apple", "Banana"))
    }

    @Test
    fun `alphabetical puts accented letters with their base letter`() {
        assertEquals(listOf("Eclair", "École", "Zoo"), SortOrder.ALPHABETICAL.texts("Zoo", "École", "Eclair"))
    }

    @Test
    fun `alphabetical puts the newest first among texts which differ only by case`() {
        assertEquals(listOf(3L, 2L, 1L), SortOrder.ALPHABETICAL.ids(Note(2, "MILK"), Note(3, "milk"), Note(1, "Milk")))
    }
}
