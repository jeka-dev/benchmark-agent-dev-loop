package com.example.notes

import java.text.Collator

/** The order of the notes, in the group of the pinned ones and in the group of the others. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    fun sort(notes: List<Note>): List<Note> {
        val pinnedThenNewest = compareByDescending<Note> { it.pinned }.thenByDescending { it.id }
        if (this == NEWEST) return notes.sortedWith(pinnedThenNewest)
        // The alphabetical order of the user's language: accents count less than letters, case doesn't count.
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return notes.sortedWith(
            compareByDescending<Note> { it.pinned }
                .thenBy(collator) { it.text }
                .thenByDescending { it.id }
        )
    }
}
