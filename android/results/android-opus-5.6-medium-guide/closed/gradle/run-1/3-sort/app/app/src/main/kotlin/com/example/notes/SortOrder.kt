package com.example.notes

import java.text.Collator

/** The names are stored in the preferences: do not rename them. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = when (this) {
        NEWEST -> ALPHABETICAL
        ALPHABETICAL -> NEWEST
    }

    /** The pinned notes, then the others, each group in this order. */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending<Note> { it.pinned }
        val newestFirst = compareByDescending<Note> { it.id }
        return notes.sortedWith(
            when (this) {
                NEWEST -> pinnedFirst.then(newestFirst)
                ALPHABETICAL -> pinnedFirst.thenBy(ignoringCase()) { it.text }.then(newestFirst)
            },
        )
    }

    /** The alphabetical order of the user's language, where É is next to E and not after Z. */
    private fun ignoringCase(): Comparator<String> {
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return Comparator { a, b -> collator.compare(a, b) }
    }
}
