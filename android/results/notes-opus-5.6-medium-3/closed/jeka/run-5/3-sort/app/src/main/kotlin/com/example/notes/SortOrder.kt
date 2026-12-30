package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** The pinned notes, then the others, each group in this order. */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending(Note::pinned)
        return notes.sortedWith(
            when (this) {
                NEWEST -> pinnedFirst.thenByDescending(Note::id)
                ALPHABETICAL -> pinnedFirst.thenBy(ignoringCase(), Note::text).thenByDescending(Note::id)
            },
        )
    }

    /** The alphabetical order of the user's language, where É is next to E, and not after Z. */
    private fun ignoringCase(): Comparator<String> {
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return Comparator { a, b -> collator.compare(a, b) }
    }
}
