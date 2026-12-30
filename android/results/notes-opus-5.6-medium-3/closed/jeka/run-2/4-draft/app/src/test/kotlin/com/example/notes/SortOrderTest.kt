package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    private fun sorted(order: SortOrder, vararg notes: Note) = order.sort(notes.toList())

    private fun alphabetical(vararg texts: String) =
        sorted(SortOrder.ALPHABETICAL, *texts.map { Note(text = it) }.toTypedArray()).map { it.text }

    @Test
    fun `newest keeps the order of the database`() {
        val notes = arrayOf(Note(1, "b", pinned = true), Note(3, "c"), Note(2, "a"))
        assertEquals(notes.toList(), sorted(SortOrder.NEWEST, *notes))
    }

    @Test
    fun `alphabetical ignores case`() =
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), alphabetical("Date", "cherry", "Banana", "apple"))

    @Test
    fun `alphabetical puts accented letters next to the plain ones`() =
        assertEquals(listOf("dessert", "Éclair", "fruit", "zoo"), alphabetical("zoo", "Éclair", "fruit", "dessert"))

    @Test
    fun `alphabetical keeps the newest first for texts that differ only by case`() {
        val notes = arrayOf(Note(3, "milk"), Note(2, "Milk"), Note(1, "milk"))
        assertEquals(notes.toList(), sorted(SortOrder.ALPHABETICAL, *notes))
    }

    @Test
    fun `alphabetical keeps the pinned notes first, sorted too`() = assertEquals(
        listOf("Yak", "zebra", "ant", "Bee"),
        sorted(
            SortOrder.ALPHABETICAL,
            Note(4, "zebra", pinned = true),
            Note(1, "Yak", pinned = true),
            Note(3, "Bee"),
            Note(2, "ant"),
        ).map { it.text },
    )
}
