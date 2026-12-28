package com.example.notes

import android.icu.text.Collator

/** The order of the notes, within the pinned ones and within the others. The names are stored: don't change them. */
enum class SortOrder {

    NEWEST {
        override fun comparator() = compareByDescending<Note> { it.id }
    },

    /** Ignores case, but not accents. Notes with the same text are listed the newest first. */
    A_Z {
        override fun comparator(): Comparator<Note> {
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            return Comparator<Note> { a, b -> collator.compare(a.text, b.text) }.then(NEWEST.comparator())
        }
    };

    protected abstract fun comparator(): Comparator<Note>

    fun next(): SortOrder = entries[(ordinal + 1) % entries.size]

    /** The pinned notes, then the others, each group in this order. */
    fun sort(notes: List<Note>): List<Note> =
        notes.sortedWith(compareByDescending<Note> { it.pinned }.then(comparator()))
}
