package com.example.notes

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The order of the notes, on the plain JVM. */
class SortOrderTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setUp() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun tearDown() = Locale.setDefault(defaultLocale)

    private val notes = listOf(
        Note(1, "banana"),
        Note(2, "Zucchini", pinned = true),
        Note(3, "Cherry"),
        Note(4, "apple"),
        Note(5, "avocado", pinned = true),
        Note(6, "Blueberry"),
        Note(7, "Mango", pinned = true),
    )

    @Test
    fun `newest first, in each group`() {
        assertEquals(listOf(7L, 5L, 2L, 6L, 4L, 3L, 1L), notes.sortedBy(SortOrder.NEWEST).map { it.id })
    }

    @Test
    fun `alphabetical ignoring case, in each group`() {
        assertEquals(
            listOf("avocado", "Mango", "Zucchini", "apple", "banana", "Blueberry", "Cherry"),
            notes.sortedBy(SortOrder.A_TO_Z).map { it.text },
        )
    }

    @Test
    fun `the same text, whatever its case, is newest first in alphabetical order`() {
        val same = listOf(Note(1, "milk"), Note(3, "milk"), Note(2, "MILK"), Note(4, "Bread"))
        assertEquals(listOf(4L, 3L, 2L, 1L), same.sortedBy(SortOrder.A_TO_Z).map { it.id })
    }

    @Test
    fun `accented letters are sorted with their base letter`() {
        val accented = listOf(Note(1, "zebra"), Note(2, "Éclair"), Note(3, "fig"), Note(4, "date"))
        assertEquals(
            listOf("date", "Éclair", "fig", "zebra"),
            accented.sortedBy(SortOrder.A_TO_Z).map { it.text },
        )
    }
}
