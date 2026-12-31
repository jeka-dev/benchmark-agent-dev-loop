package com.example.notes

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SortOrderTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun setUp() = Locale.setDefault(Locale.US)

    @After
    fun tearDown() = Locale.setDefault(defaultLocale)

    private fun notes(vararg texts: String) = texts.mapIndexed { i, text -> Note(i + 1L, text) }

    private fun SortOrder.sorted(notes: List<Note>) = sort(notes).map { it.text }

    @Test
    fun `newest sorts by age`() {
        assertEquals(listOf("b", "c", "a"), SortOrder.NEWEST.sorted(notes("a", "c", "b")))
    }

    @Test
    fun `alphabetical ignores case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            SortOrder.ALPHABETICAL.sorted(notes("Date", "cherry", "Banana", "apple")),
        )
    }

    @Test
    fun `alphabetical puts accented letters next to the plain ones`() {
        assertEquals(
            listOf("Eclair", "Élan", "Fig"),
            SortOrder.ALPHABETICAL.sorted(notes("Fig", "Élan", "Eclair")),
        )
    }

    @Test
    fun `alphabetical puts the newest first when only the case differs`() {
        assertEquals(listOf("MILK", "milk", "Milk"), SortOrder.ALPHABETICAL.sorted(notes("Milk", "milk", "MILK")))
    }

    @Test
    fun `the pinned notes come first, in the chosen order too`() {
        val notes = notes("a", "D", "b", "C").map { it.copy(pinned = it.text in setOf("b", "D")) }
        assertEquals(listOf("b", "D", "C", "a"), SortOrder.NEWEST.sorted(notes))
        assertEquals(listOf("b", "D", "a", "C"), SortOrder.ALPHABETICAL.sorted(notes))
    }
}
