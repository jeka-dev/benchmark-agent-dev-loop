package com.example.notes

import java.text.Collator

/** The order of the notes. Whatever it is, the pinned notes come first. The names are stored: don't change them. */
enum class SortOrder {
    NEWEST,
    A_TO_Z;

    fun next(): SortOrder = if (this == NEWEST) A_TO_Z else NEWEST

    /** Sorts notes given in the order of [NoteDao.observeNotes]: notes of the same text stay the newest first. */
    fun sort(notes: List<Note>): List<Note> = when (this) {
        NEWEST -> notes
        A_TO_Z -> {
            // The alphabetical order of the user's language. SECONDARY: ignores case, but not accents.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            notes.sortedWith(compareByDescending<Note> { it.pinned }.thenBy(collator) { it.text })
        }
    }
}
