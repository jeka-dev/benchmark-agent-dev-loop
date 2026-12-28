package com.example.notes

import java.text.Collator

/** The names are stored in the settings: do not rename them. */
enum class SortOrder {
    NEWEST,
    A_TO_Z;

    fun next(): SortOrder = when (this) {
        NEWEST -> A_TO_Z
        A_TO_Z -> NEWEST
    }
}

/** The pinned notes, then the others, in the given order in each group. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending(Note::pinned)
    val newestFirst = compareByDescending(Note::id)
    return when (order) {
        SortOrder.NEWEST -> sortedWith(pinnedFirst.then(newestFirst))
        SortOrder.A_TO_Z -> {
            // The alphabetical order of the user's language: "é" is next to "e", not after "z".
            val alphabet = Collator.getInstance().apply { strength = Collator.SECONDARY } // Ignores case.
            sortedWith(pinnedFirst.thenBy(alphabet, Note::text).then(newestFirst))
        }
    }
}
