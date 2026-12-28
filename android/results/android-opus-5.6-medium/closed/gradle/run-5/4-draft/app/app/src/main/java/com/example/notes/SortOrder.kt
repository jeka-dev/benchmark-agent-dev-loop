package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    A_TO_Z;

    fun next(): SortOrder = if (this == NEWEST) A_TO_Z else NEWEST
}

/**
 * Puts the notes in the chosen order, the pinned ones first. They are given as [NoteDao.observeAll]
 * lists them: the pinned ones first, then the newest first. Sorting is stable, so notes with the
 * same text keep that order.
 */
fun List<Note>.inOrder(order: SortOrder): List<Note> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.A_TO_Z -> {
        // The alphabetical order of the user's language: "É" is next to "E", not after "Z".
        val alphabetical = Collator.getInstance().apply {
            strength = Collator.SECONDARY // ignores case, but not accents
            decomposition = Collator.CANONICAL_DECOMPOSITION
        }
        sortedWith(compareByDescending<Note> { it.pinned }.thenBy(alphabetical) { it.text })
    }
}
