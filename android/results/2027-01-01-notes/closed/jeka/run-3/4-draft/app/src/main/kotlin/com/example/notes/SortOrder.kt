package com.example.notes

import android.icu.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = entries[(ordinal + 1) % entries.size]
}

/** The pinned notes, then the others, in the given order in each group. */
fun List<Note>.sortedFor(order: SortOrder): List<Note> {
    val newestFirst = compareByDescending<Note> { it.id }
    val inGroup = when (order) {
        SortOrder.NEWEST -> newestFirst
        SortOrder.ALPHABETICAL -> {
            // The alphabetical order of the user's language: "École" comes before "Zoo".
            // The secondary strength ignores the case, but not the accents.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            Comparator<Note> { a, b -> collator.compare(a.text, b.text) }.then(newestFirst)
        }
    }
    return sortedWith(compareByDescending<Note> { it.pinned }.then(inGroup))
}
