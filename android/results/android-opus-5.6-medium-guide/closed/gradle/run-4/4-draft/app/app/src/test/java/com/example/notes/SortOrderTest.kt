package com.example.notes

import com.example.notes.data.Note
import com.example.notes.data.SortOrder
import com.example.notes.data.SortOrder.ALPHABETICAL
import com.example.notes.data.SortOrder.NEWEST
import com.example.notes.data.sortedInOrder
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The rules on the order of the notes, in plain JVM code. */
class SortOrderTest {
    private val defaultLocale = Locale.getDefault()

    @Before
    fun setLocale() = Locale.setDefault(Locale.ENGLISH)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    /** Notes from the oldest to the newest; a leading * means pinned. */
    private fun notes(vararg texts: String) = texts.mapIndexed { index, text ->
        Note(id = index + 1L, text = text.removePrefix("*"), pinned = text.startsWith("*"))
    }

    private fun List<Note>.textsIn(order: SortOrder) = sortedInOrder(order).map { it.text }

    @Test
    fun `newest puts the pinned notes first, the newest first in each group`() {
        assertEquals(
            listOf("d", "b", "a", "e", "c"),
            notes("c", "*b", "e", "*d", "a").textsIn(NEWEST),
        )
    }

    @Test
    fun `alphabetical ignores the case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            notes("cherry", "Banana", "Date", "apple").textsIn(ALPHABETICAL),
        )
    }

    @Test
    fun `alphabetical puts the pinned notes first, in alphabetical order too`() {
        assertEquals(
            listOf("Yam", "zucchini", "apple", "Banana"),
            notes("*zucchini", "Banana", "*Yam", "apple").textsIn(ALPHABETICAL),
        )
    }

    @Test
    fun `alphabetical puts accented letters next to the plain ones`() {
        assertEquals(
            listOf("Eclair", "éclair", "Egg", "Fig"),
            notes("Fig", "Egg", "éclair", "Eclair").textsIn(ALPHABETICAL),
        )
    }

    @Test
    fun `notes that differ only by case are the newest first`() {
        assertEquals(
            listOf("TEA", "tea", "Tea"),
            notes("Tea", "tea", "TEA").textsIn(ALPHABETICAL),
        )
    }

    @Test
    fun `the orders alternate`() {
        assertEquals(ALPHABETICAL, NEWEST.next())
        assertEquals(NEWEST, ALPHABETICAL.next())
    }
}
