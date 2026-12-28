package com.example.notes

import android.icu.text.Collator

/** The order of the notes. In each one, the pinned notes come first. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    val next: SortOrder get() = entries[(ordinal + 1) % entries.size]

    fun sort(notes: List<Note>): List<Note> {
        val newestFirst = compareByDescending<Note> { it.pinned }.thenByDescending { it.id }
        return when (this) {
            NEWEST -> notes.sortedWith(newestFirst)
            ALPHABETICAL -> {
                // The alphabetical order of the user's language, with 'é' near 'e'. SECONDARY ignores the case.
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                notes.sortedWith(
                    compareByDescending<Note> { it.pinned }
                        .thenComparator { a, b -> collator.compare(a.text, b.text) }
                        .then(newestFirst),
                )
            }
        }
    }
}
