package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.SortOrder
import com.example.notes.data.SortOrder.ALPHABETICAL
import com.example.notes.data.SortOrder.NEWEST
import com.example.notes.data.sortedForDisplay
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SortOrderTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setUp() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun tearDown() = Locale.setDefault(defaultLocale)

    @Test
    fun `the alphabetical order ignores the case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            sorted(ALPHABETICAL, "Date", "apple", "cherry", "Banana"),
        )
    }

    @Test
    fun `an accented letter is next to the letter without accent`() {
        assertEquals(
            listOf("Eat", "Éclair", "Fig", "Zoo"),
            sorted(ALPHABETICAL, "Zoo", "Éclair", "Fig", "Eat"),
        )
    }

    @Test
    fun `the texts which differ only by the case are the newest first`() {
        assertEquals(listOf("MILK", "milk", "Milk"), sorted(ALPHABETICAL, "Milk", "milk", "MILK"))
    }

    @Test
    fun `the pinned notes come first in both orders`() {
        val notes = listOf(
            Note(1, "a"),
            Note(2, "Y", pinned = true),
            Note(3, "b"),
            Note(4, "x", pinned = true),
            Note(5, "z", pinned = true),
        )

        assertEquals(listOf("z", "x", "Y", "b", "a"), notes.sortedForDisplay(NEWEST).map { it.text })
        assertEquals(
            listOf("x", "Y", "z", "a", "b"),
            notes.sortedForDisplay(ALPHABETICAL).map { it.text },
        )
    }

    /** Sorts notes created in the order of [texts]. */
    private fun sorted(order: SortOrder, vararg texts: String): List<String> =
        texts.mapIndexed { index, text -> Note(index + 1L, text) }
            .sortedForDisplay(order)
            .map { it.text }
}
