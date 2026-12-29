package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    /**
     * Sorts notes given with the pinned ones first, then the newest first, as the database does.
     * The pinned notes stay first, and the notes with the same text stay the newest first.
     */
    fun sort(notes: List<Note>): List<Note> = when (this) {
        NEWEST -> notes
        ALPHABETICAL -> {
            // The alphabetical order of the user's language: "Éclair" is before "Fruit", not after "Zoo".
            val ignoringCase = Collator.getInstance().apply { strength = Collator.SECONDARY }
            notes.sortedWith(compareByDescending<Note> { it.pinned }.thenBy(ignoringCase) { it.text })
        }
    }
}
