package com.example.notes

import java.text.Collator

/** The orders the user can choose. The names are stored: renaming one loses the choice of the users. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = entries[(ordinal + 1) % entries.size]

    /** Sorts the notes in this order, the pinned ones first. The notes with the same text are the newest first. */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending<Note> { it.pinned }
        val chosen = when (this) {
            NEWEST -> pinnedFirst
            ALPHABETICAL -> {
                // The alphabetical order of the user's language: accents count less than letters, and case is ignored.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                pinnedFirst.thenComparator { a, b -> collator.compare(a.text, b.text) }
            }
        }
        return notes.sortedWith(chosen.thenByDescending { it.id })
    }
}
