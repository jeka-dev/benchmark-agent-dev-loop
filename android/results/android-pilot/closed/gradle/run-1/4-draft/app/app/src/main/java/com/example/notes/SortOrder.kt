package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** Sorts [notes]: the pinned ones, then the others, in this order in each group. */
    fun sort(notes: List<Note>): List<Note> {
        val newestFirst = compareByDescending<Note> { it.id }
        val order = when (this) {
            NEWEST -> newestFirst
            ALPHABETICAL -> {
                // Follows the language of the device, so that É is next to E and not after Z.
                // The secondary strength ignores the case, but not the accents.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                compareBy<Note, String>(collator::compare) { it.text }.then(newestFirst)
            }
        }
        return notes.sortedWith(compareByDescending<Note> { it.pinned }.then(order))
    }
}
