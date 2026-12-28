package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST, ALPHABETICAL;

    /** Sorts the notes, the pinned ones first. The notes with the same text are sorted the newest first. */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending(Note::pinned)
        val order = when (this) {
            NEWEST -> pinnedFirst
            ALPHABETICAL -> pinnedFirst.thenBy(ignoringCase(), Note::text)
        }
        return notes.sortedWith(order.thenByDescending(Note::id))
    }

    /** The alphabetical order of the user's language, where É comes with E rather than after Z. */
    private fun ignoringCase() = Collator.getInstance().apply {
        strength = Collator.SECONDARY
        decomposition = Collator.CANONICAL_DECOMPOSITION
    }
}
