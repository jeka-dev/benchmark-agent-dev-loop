package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {
    private fun List<Note>.ids() = map { it.id }

    @Test
    fun newestKeepsTheOrderOfTheDatabase() {
        val notes = listOf(Note(1, "b", pinned = true), Note(3, "c"), Note(2, "a"))
        assertEquals(notes, notes.sortedBy(SortOrder.NEWEST))
    }

    @Test
    fun aToZIgnoresCase() {
        val notes = listOf(Note(4, "banana"), Note(3, "Cherry"), Note(2, "apple"), Note(1, "Banana split"))
        assertEquals(
            listOf("apple", "banana", "Banana split", "Cherry"),
            notes.sortedBy(SortOrder.A_TO_Z).map { it.text },
        )
    }

    @Test
    fun aToZPutsAccentedLettersNextToTheirBaseLetter() {
        val notes = listOf(Note(3, "zoo"), Note(2, "Éclair"), Note(1, "fig"))
        assertEquals(listOf<Long>(2, 1, 3), notes.sortedBy(SortOrder.A_TO_Z).ids())
    }

    @Test
    fun aToZSortsThePinnedNotesFirstThenTheOthers() {
        val notes = listOf(
            Note(5, "Pear", pinned = true),
            Note(2, "orange", pinned = true),
            Note(4, "Banana"),
            Note(3, "apple"),
        )
        assertEquals(listOf<Long>(2, 5, 3, 4), notes.sortedBy(SortOrder.A_TO_Z).ids())
    }

    @Test
    fun aToZKeepsTheNewestFirstWhenTextsDifferOnlyByCase() {
        val notes = listOf(Note(3, "milk"), Note(2, "MILK"), Note(1, "Milk"))
        assertEquals(listOf<Long>(3, 2, 1), notes.sortedBy(SortOrder.A_TO_Z).ids())
    }
}
