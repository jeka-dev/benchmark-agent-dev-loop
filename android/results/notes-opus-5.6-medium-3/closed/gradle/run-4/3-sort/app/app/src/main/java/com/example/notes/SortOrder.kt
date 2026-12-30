package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    A_TO_Z;

    fun next(): SortOrder = if (this == NEWEST) A_TO_Z else NEWEST

    /** Sorts [notes]: the pinned ones, then the others, each group in this order. */
    fun sort(notes: List<Note>): List<Note> {
        val newestFirst = compareByDescending(Note::id)
        val inGroup = when (this) {
            NEWEST -> newestFirst
            // The order of the language of the user, where É is next to E. SECONDARY ignores the case, not the accents.
            A_TO_Z -> {
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                Comparator<Note> { a, b -> collator.compare(a.text, b.text) }.then(newestFirst)
            }
        }
        return notes.sortedWith(compareByDescending(Note::pinned).then(inGroup))
    }
}
