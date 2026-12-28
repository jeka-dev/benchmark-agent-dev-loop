package com.example.notes

import android.icu.text.Collator

/** The order of the notes. The pinned ones come first in every order. The names are stored: don't rename them. */
enum class SortOrder {
    NEWEST,
    A_Z;

    fun next() = if (this == NEWEST) A_Z else NEWEST

    fun sort(notes: List<Note>): List<Note> = notes.sortedWith(
        compareByDescending<Note> { it.pinned }
            .run { if (this@SortOrder == A_Z) thenBy(alphabetical(), Note::text) else this }
            .thenByDescending { it.id }
    )

    /** The alphabetical order of the user's language: ignores case, and puts accented letters next to the plain ones. */
    private fun alphabetical(): Comparator<String> {
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return Comparator { a, b -> collator.compare(a, b) }
    }
}
