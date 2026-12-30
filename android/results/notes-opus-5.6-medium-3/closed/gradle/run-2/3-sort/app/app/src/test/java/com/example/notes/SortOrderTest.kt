package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {
    @Test
    fun `the alphabetical order ignores the case`() {
        assertEquals(listOf("a", "B", "c", "D"), alphabetical("D", "a", "c", "B"))
    }

    @Test
    fun `the alphabetical order puts accented letters next to the plain ones`() {
        assertEquals(listOf("eclair", "Éclair", "zebra"), alphabetical("zebra", "Éclair", "eclair"))
    }

    @Test
    fun `texts that differ only by the case are the newest first`() {
        assertEquals(listOf("MILK", "milk", "Milk"), alphabetical("Milk", "milk", "MILK"))
    }

    /** Sorts notes created in the order of [texts]. */
    private fun alphabetical(vararg texts: String) = texts
        .mapIndexed { index, text -> Note(id = index + 1L, text = text) }
        .sortedIn(SortOrder.ALPHABETICAL)
        .map { it.text }
}
