package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    /** Creates notes in the given order, and returns them the newest first. The ones ending with `*` are pinned. */
    private fun created(vararg texts: String) = texts
        .mapIndexed { i, text -> Note(id = i + 1L, text = text.removeSuffix("*"), pinned = text.endsWith("*")) }
        .reversed()

    private fun SortOrder.texts(vararg texts: String) = sort(created(*texts)).map { it.text }

    @Test
    fun `newest shows the pinned notes first, the newest first in each group`() {
        assertEquals(listOf("c", "b", "d", "a"), SortOrder.NEWEST.texts("a", "b*", "c*", "d"))
    }

    @Test
    fun `A-Z ignores case`() {
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), SortOrder.A_TO_Z.texts("Date", "cherry", "apple", "Banana"))
    }

    @Test
    fun `A-Z shows the pinned notes first, in alphabetical order too`() {
        assertEquals(listOf("Y", "z", "a", "B"), SortOrder.A_TO_Z.texts("Y*", "B", "z*", "a"))
    }

    @Test
    fun `A-Z puts the accented letters next to the plain ones`() {
        assertEquals(listOf("eat", "Éclair", "egg", "zoo"), SortOrder.A_TO_Z.texts("zoo", "Éclair", "egg", "eat"))
    }

    @Test
    fun `A-Z shows the newest first when only the case differs`() {
        assertEquals(listOf(3L, 2L, 1L), SortOrder.A_TO_Z.sort(created("milk", "MILK", "Milk")).map { it.id })
    }
}
