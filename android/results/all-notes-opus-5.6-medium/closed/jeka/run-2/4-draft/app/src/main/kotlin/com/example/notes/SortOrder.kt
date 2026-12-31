package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** Sorts the notes in this order, the pinned ones first. Notes with the same text: the newest first. */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending<Note> { it.pinned }
        val comparator = when (this) {
            NEWEST -> pinnedFirst
            ALPHABETICAL -> {
                // The alphabetical order of the user's language: ignores case, and puts 'é' next to 'e'.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                pinnedFirst.thenComparing({ it.text }, collator::compare)
            }
        }
        return notes.sortedWith(comparator.thenByDescending { it.id })
    }
}
