package com.example.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SortOrderTest {
    private fun sort(order: SortOrder, vararg notes: Note) =
        notes.toList().sortedFor(order).map { it.id }

    @Test
    fun newestPutsThePinnedFirstThenTheNewestInEachGroup() = assertEquals(
        listOf(3L, 1L, 4L, 2L),
        sort(
            SortOrder.NEWEST,
            Note(1, "a", pinned = true), Note(2, "b"), Note(3, "c", pinned = true), Note(4, "d"),
        ),
    )

    @Test
    fun alphabeticalIgnoresCase() = assertEquals(
        listOf(2L, 1L, 4L, 3L),
        sort(
            SortOrder.ALPHABETICAL,
            Note(1, "Banana"), Note(2, "apple"), Note(3, "Date"), Note(4, "cherry"),
        ),
    )

    @Test
    fun alphabeticalPutsThePinnedFirstInAlphabeticalOrderToo() = assertEquals(
        listOf(2L, 4L, 3L, 1L),
        sort(
            SortOrder.ALPHABETICAL,
            Note(1, "b"), Note(2, "Y", pinned = true), Note(3, "A"), Note(4, "z", pinned = true),
        ),
    )

    @Test
    fun alphabeticalPutsAccentedLettersNextToTheirBaseLetter() = assertEquals(
        listOf(2L, 1L, 3L),
        sort(SortOrder.ALPHABETICAL, Note(1, "Éclair"), Note(2, "date"), Note(3, "fig")),
    )

    @Test
    fun alphabeticalPutsTheNewestFirstAmongTextsThatDifferOnlyByCase() = assertEquals(
        listOf(3L, 2L, 1L),
        sort(SortOrder.ALPHABETICAL, Note(1, "milk"), Note(2, "Milk"), Note(3, "milk")),
    )
}
