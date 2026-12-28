package com.example.notes

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SortOrderTest {
    private val locale = Locale.getDefault()

    @Before
    fun setLocale() = Locale.setDefault(Locale.US)

    @After
    fun resetLocale() = Locale.setDefault(locale)

    /** Sorts notes added in the order of [texts]; those that start with * are pinned. */
    private fun SortOrder.sortTexts(vararg texts: String): List<String> =
        sort(texts.mapIndexed { i, text -> Note(i + 1L, text, pinned = text.startsWith("*")) }
            .map { it.copy(text = it.text.removePrefix("*")) })
            .map { it.text }

    @Test
    fun `newest puts the last added first`() {
        assertEquals(listOf("b", "c", "a"), SortOrder.NEWEST.sortTexts("a", "c", "b"))
    }

    @Test
    fun `A-Z ignores the case`() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            SortOrder.ALPHABETICAL.sortTexts("Date", "cherry", "apple", "Banana"),
        )
    }

    @Test
    fun `A-Z puts accented letters next to the plain ones`() {
        assertEquals(
            listOf("Eat", "éclair", "Élan", "Fish"),
            SortOrder.ALPHABETICAL.sortTexts("Fish", "Élan", "éclair", "Eat"),
        )
    }

    @Test
    fun `A-Z puts the newest first among texts that only differ by their case`() {
        assertEquals(listOf("MILK", "milk", "Milk"), SortOrder.ALPHABETICAL.sortTexts("Milk", "milk", "MILK"))
    }

    @Test
    fun `the pinned notes come first, in the chosen order too`() {
        val texts = arrayOf("*b", "c", "*Z", "a", "*D")
        assertEquals(listOf("D", "Z", "b", "a", "c"), SortOrder.NEWEST.sortTexts(*texts))
        assertEquals(listOf("b", "D", "Z", "a", "c"), SortOrder.ALPHABETICAL.sortTexts(*texts))
    }
}
