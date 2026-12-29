package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/** Sorts the notes in the [order], the pinned ones always first. */
fun List<Note>.sortedIn(order: SortOrder): List<Note> {
    val newest = compareByDescending<Note> { it.id }
    val inGroup = when (order) {
        SortOrder.NEWEST -> newest
        SortOrder.ALPHABETICAL -> {
            // The alphabetical order of the user's language: é is next to e, not after z.
            // The secondary strength ignores the case, but not the accents.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            compareBy<Note, String>(collator) { it.text }.then(newest)
        }
    }
    return sortedWith(compareByDescending<Note> { it.pinned }.then(inGroup))
}
