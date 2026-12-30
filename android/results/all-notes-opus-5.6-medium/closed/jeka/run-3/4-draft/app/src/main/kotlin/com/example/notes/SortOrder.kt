package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/** The pinned notes, then the others, each group in the given order. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending(Note::pinned)
    val comparator = when (order) {
        SortOrder.NEWEST -> pinnedFirst
        SortOrder.ALPHABETICAL -> {
            // The alphabetical order of the language of the user. SECONDARY ignores the case, but not the accents.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            pinnedFirst.thenComparing(Note::text, collator)
        }
    }
    return sortedWith(comparator.thenByDescending(Note::id))
}
