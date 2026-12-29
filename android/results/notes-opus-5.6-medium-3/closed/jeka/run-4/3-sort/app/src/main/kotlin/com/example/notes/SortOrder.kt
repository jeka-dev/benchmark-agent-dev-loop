package com.example.notes

import java.text.Collator

/** The order of the notes in each group: the pinned notes, then the others. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST
}

/** The pinned notes always come first. The notes with the same text, ignoring case, are the newest first. */
fun List<Note>.sortedBy(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending<Note> { it.pinned }
    val inGroup = when (order) {
        SortOrder.NEWEST -> pinnedFirst
        SortOrder.ALPHABETICAL -> {
            // The rules of the user's language, as É next to E. SECONDARY: ignores case, but not accents
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            pinnedFirst.thenBy(collator) { it.text }
        }
    }
    return sortedWith(inGroup.thenByDescending { it.id })
}
