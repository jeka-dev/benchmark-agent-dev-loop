package com.example.notes.data

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** Sorts [notes], given the newest first. The pinned ones always come first. */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending<Note> { it.pinned }
        return when (this) {
            NEWEST -> notes.sortedWith(pinnedFirst)
            ALPHABETICAL -> {
                // Follows the language of the user, accents included. SECONDARY ignores the case only.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                notes.sortedWith(pinnedFirst.thenBy(collator) { it.text })
            }
        }
    }
}
