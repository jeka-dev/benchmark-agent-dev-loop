package com.example.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SortOrderTest {

    /** The texts, once sorted. They are given from the oldest to the newest, the pinned ones starting with a star. */
    private fun SortOrder.sorted(vararg texts: String): List<String> =
        sort(texts.mapIndexed { i, text -> Note(i + 1L, text.removePrefix("*"), text.startsWith("*")) })
            .map { if (it.pinned) "*${it.text}" else it.text }

    @Test
    fun `newest, the pinned first`() =
        assertEquals(listOf("*a", "*b", "d", "c"), SortOrder.NEWEST.sorted("*b", "c", "*a", "d"))

    @Test
    fun `alphabetical, the pinned first`() =
        assertEquals(listOf("*b", "*D", "a", "C"), SortOrder.ALPHABETICAL.sorted("a", "*b", "C", "*D"))

    @Test
    fun `alphabetical ignores case`() =
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), SortOrder.ALPHABETICAL.sorted("Date", "cherry", "Banana", "apple"))

    @Test
    fun `alphabetical ignores case of accented letters, and keeps them next to the plain ones`() =
        assertEquals(listOf("eat", "Écrire", "être", "fly"), SortOrder.ALPHABETICAL.sorted("fly", "être", "Écrire", "eat"))

    @Test
    fun `texts that differ only by case are the newest first`() =
        assertEquals(listOf("MILK", "milk", "Milk"), SortOrder.ALPHABETICAL.sorted("Milk", "milk", "MILK"))
}
