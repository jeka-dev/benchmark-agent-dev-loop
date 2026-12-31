package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** The pinned notes come first, and this order applies in each group. */
    fun sort(notes: List<Note>): List<Note> {
        val newestFirst = compareByDescending(Note::id)
        val inGroup = when (this) {
            NEWEST -> newestFirst
            ALPHABETICAL -> {
                // The alphabetical order of the user's language, where É is next to E. SECONDARY ignores the case.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                compareBy<Note, String>(collator::compare) { it.text }.then(newestFirst)
            }
        }
        return notes.sortedWith(compareByDescending(Note::pinned).then(inGroup))
    }
}
