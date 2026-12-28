package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/** The notes in the given order, the pinned ones first. */
fun List<Note>.sortedFor(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending<Note> { it.pinned }
    val chosen = when (order) {
        SortOrder.NEWEST -> pinnedFirst
        // The rules of the user's language, so that "é" is next to "e"; SECONDARY ignores case.
        SortOrder.ALPHABETICAL -> pinnedFirst.thenBy(
            Collator.getInstance().apply { strength = Collator.SECONDARY },
        ) { it.text }
    }
    return sortedWith(chosen.thenByDescending { it.id })
}
