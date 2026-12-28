package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    @Test
    fun `the alphabetical order ignores case and knows accents`() {
        val notes = listOf("Zebra", "éclair", "fig", "apple", "Egg", "Banana").mapIndexed { i, text -> Note(9L - i, text) }
        assertEquals(
            listOf("apple", "Banana", "éclair", "Egg", "fig", "Zebra"),
            SortOrder.A_TO_Z.sort(notes).map { it.text },
        )
    }

    @Test
    fun `notes differing only by case stay the newest first`() {
        val notes = listOf(Note(3, "milk"), Note(2, "Milk"), Note(1, "milk"))
        assertEquals(notes, SortOrder.A_TO_Z.sort(notes))
    }
}
