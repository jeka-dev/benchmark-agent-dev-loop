package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class) // for the collator of Android
class SortOrderTest {

    private fun alphabetical(vararg texts: String) = SortOrder.ALPHABETICAL
        .sort(texts.mapIndexed { index, text -> Note(index + 1L, text) })
        .map { it.text }

    @Test
    fun `newest sorts the newest first, in each group`() {
        val notes = listOf(
            Note(1, "a"),
            Note(2, "b", pinned = true),
            Note(3, "c"),
            Note(4, "d", pinned = true),
        )
        assertEquals(listOf(4L, 2L, 3L, 1L), SortOrder.NEWEST.sort(notes).map { it.id })
    }

    @Test
    fun `A-Z ignores case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            alphabetical("Date", "cherry", "apple", "Banana"),
        )
    }

    @Test
    fun `A-Z puts accented letters next to the plain ones`() {
        assertEquals(listOf("Eat", "Écrire", "Zoo"), alphabetical("Zoo", "Écrire", "Eat"))
    }

    @Test
    fun `A-Z puts the pinned notes first, in alphabetical order too`() {
        val notes = listOf(
            Note(1, "b"),
            Note(2, "Z", pinned = true),
            Note(3, "A"),
            Note(4, "y", pinned = true),
        )
        assertEquals(listOf("y", "Z", "A", "b"), SortOrder.ALPHABETICAL.sort(notes).map { it.text })
    }

    @Test
    fun `A-Z puts the newest first among texts that differ only by case`() {
        assertEquals(listOf("MILK", "milk", "Milk"), alphabetical("Milk", "milk", "MILK"))
    }
}
