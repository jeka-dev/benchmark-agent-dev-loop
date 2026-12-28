package com.example.notes

import java.text.Collator

/** The names are stored in the settings: do not change them. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = entries[(ordinal + 1) % entries.size]

    /** Sorts [notes], given as the database does: the pinned first, the newest first in each group. */
    fun sort(notes: List<Note>): List<Note> = when (this) {
        NEWEST -> notes
        ALPHABETICAL -> {
            // The alphabet of the language of the user, where É comes next to E.
            val collator = Collator.getInstance().apply {
                strength = Collator.SECONDARY // Ignores case, not accents.
                decomposition = Collator.CANONICAL_DECOMPOSITION
            }
            // The sort is stable: equal texts stay the newest first.
            notes.sortedWith(compareByDescending<Note> { it.pinned }.thenBy(collator) { it.text })
        }
    }
}
