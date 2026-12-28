package com.example.notes

import android.icu.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = entries[(ordinal + 1) % entries.size]

    /**
     * Sorts [notes], given the newest first, in this order, with the pinned ones first.
     * Notes with the same text stay the newest first.
     */
    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending<Note> { it.pinned }
        return notes.sortedWith(
            when (this) {
                NEWEST -> pinnedFirst
                ALPHABETICAL -> {
                    // The order of the user's language. The secondary strength ignores the case,
                    // but not the accents.
                    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                    pinnedFirst.thenBy(collator::compare) { it.text }
                }
            },
        )
    }
}
