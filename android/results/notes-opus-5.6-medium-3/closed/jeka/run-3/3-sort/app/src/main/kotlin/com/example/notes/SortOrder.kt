package com.example.notes

import java.text.Collator

/** The order of the notes. The names are stored on the phones: do not change them. */
enum class SortOrder {
    NEWEST,
    A_TO_Z;

    fun next() = if (this == NEWEST) A_TO_Z else NEWEST

    /**
     * Sorts notes that are given the newest first, as [NoteDao.observeAll] does. The pinned ones always come first.
     * Notes that have the same text, ignoring case, stay the newest first.
     */
    fun sort(notes: List<Note>): List<Note> {
        if (this == NEWEST) return notes.sortedByDescending { it.pinned }
        // The alphabetical order of the user's language: "é" is next to "e", not after "z". SECONDARY ignores case.
        val alphabetical = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return notes.sortedWith(compareByDescending<Note> { it.pinned }.thenBy(alphabetical) { it.text })
    }
}
