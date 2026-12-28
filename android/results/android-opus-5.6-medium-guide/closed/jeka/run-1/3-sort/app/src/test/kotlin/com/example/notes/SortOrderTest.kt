package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {

    private fun notes(vararg texts: String, pinned: Set<String> = emptySet()) =
        texts.mapIndexed { i, text -> Note(i + 1L, text, text in pinned) }

    private fun List<Note>.texts(order: SortOrder) = sortedBy(order).map(Note::text)

    @Test
    fun newestPutsTheLastAddedFirst() =
        assertEquals(listOf("a", "c", "b"), notes("b", "c", "a").texts(SortOrder.NEWEST))

    @Test
    fun alphabeticalIgnoresCase() =
        assertEquals(
            listOf("apple", "Banana", "cherry", "Date"),
            notes("Date", "cherry", "Banana", "apple").texts(SortOrder.A_Z),
        )

    @Test
    fun alphabeticalPutsAccentedLettersNextToTheirBaseLetter() =
        assertEquals(listOf("Date", "Éclair", "Fig"), notes("Fig", "Éclair", "Date").texts(SortOrder.A_Z))

    @Test
    fun alphabeticalPutsTheNewestFirstWhenOnlyTheCaseDiffers() =
        assertEquals(listOf("MILK", "milk", "Milk"), notes("Milk", "milk", "MILK").texts(SortOrder.A_Z))

    @Test
    fun pinnedNotesComeFirstInTheChosenOrder() {
        val notes = notes("d", "B", "a", "C", "e", pinned = setOf("d", "C", "e"))
        assertEquals(listOf("e", "C", "d", "a", "B"), notes.texts(SortOrder.NEWEST))
        assertEquals(listOf("C", "d", "e", "a", "B"), notes.texts(SortOrder.A_Z))
    }
}
