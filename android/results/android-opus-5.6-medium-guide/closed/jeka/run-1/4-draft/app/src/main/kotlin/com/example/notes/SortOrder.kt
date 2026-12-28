package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST, A_Z;

    fun next(): SortOrder = if (this == NEWEST) A_Z else NEWEST
}

/** The pinned notes, then the others, each group in the given order. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending(Note::pinned)
    return when (order) {
        SortOrder.NEWEST -> sortedWith(pinnedFirst.thenByDescending(Note::id))
        // The rules of the user's language, so that "É" comes next to "E". SECONDARY ignores the case, not the accents.
        SortOrder.A_Z -> {
            val alphabetical = Collator.getInstance().apply { strength = Collator.SECONDARY }
            sortedWith(pinnedFirst.thenBy(alphabetical, Note::text).thenByDescending(Note::id))
        }
    }
}
