package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    private fun SortOrder.sortTexts(vararg notes: Note) = sort(notes.toList()).map { it.text }

    @Test
    fun newestPutsPinnedFirstThenTheNewestInEachGroup() {
        assertEquals(
            listOf("c", "a", "d", "b"),
            SortOrder.NEWEST.sortTexts(
                Note(1, "a", pinned = true), Note(2, "b"), Note(3, "c", pinned = true), Note(4, "d"),
            ),
        )
    }

    @Test
    fun alphabeticalIgnoresCase() {
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            SortOrder.ALPHABETICAL.sortTexts(Note(1, "Date"), Note(2, "cherry"), Note(3, "apple"), Note(4, "Banana")),
        )
    }

    @Test
    fun alphabeticalPutsPinnedFirstInAlphabeticalOrderToo() {
        assertEquals(
            listOf("Yak", "zebra", "ant", "Bee"),
            SortOrder.ALPHABETICAL.sortTexts(
                Note(1, "Yak", pinned = true), Note(2, "ant"), Note(3, "zebra", pinned = true), Note(4, "Bee"),
            ),
        )
    }

    @Test
    fun alphabeticalPutsAccentedLettersWithTheirBaseLetter() {
        assertEquals(
            listOf("Eclair", "Éclair", "Fig"),
            SortOrder.ALPHABETICAL.sortTexts(Note(1, "Fig"), Note(2, "Éclair"), Note(3, "Eclair")),
        )
    }

    @Test
    fun alphabeticalPutsTheNewestFirstWhenOnlyTheCaseDiffers() {
        val notes = listOf(Note(1, "milk"), Note(2, "Milk"), Note(3, "milk"))
        assertEquals(listOf(3L, 2L, 1L), SortOrder.ALPHABETICAL.sort(notes).map { it.id })
    }
}
