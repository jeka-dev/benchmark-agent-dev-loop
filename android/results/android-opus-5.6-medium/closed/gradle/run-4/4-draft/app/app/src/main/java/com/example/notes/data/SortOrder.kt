package com.example.notes.data

import android.icu.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /** Returns [notes] in this order, the pinned ones first. */
    fun sort(notes: List<Note>): List<Note> {
        val newestFirst = compareByDescending<Note> { it.pinned }.thenByDescending { it.id }
        return when (this) {
            NEWEST -> notes.sortedWith(newestFirst)
            ALPHABETICAL -> {
                // The alphabetical order of the user's language: "É" is next to "E", not after "Z".
                val collator = Collator.getInstance()
                collator.strength = Collator.SECONDARY // ignores case, but not accents
                notes.sortedWith(
                    compareByDescending<Note> { it.pinned }
                        .thenBy(collator::compare) { it.text }
                        .then(newestFirst),
                )
            }
        }
    }
}
