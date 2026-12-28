package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/** The pinned notes, then the others, each group in the given order. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> {
    val newestFirst = compareByDescending<Note> { it.id }
    val inGroup = when (order) {
        SortOrder.NEWEST -> newestFirst
        SortOrder.ALPHABETICAL -> {
            // The alphabetical order of the user's language: ignores case, but not accents.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            compareBy<Note, String>(collator::compare) { it.text }.then(newestFirst)
        }
    }
    return sortedWith(compareByDescending<Note> { it.pinned }.then(inGroup))
}
