package com.example.notes.data

import java.text.Collator

/** The names are stored in the settings: do not change them. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    fun next(): SortOrder = entries[(ordinal + 1) % entries.size]
}

/** The pinned notes, then the others, each group in the given [order]. */
fun List<Note>.sortedForDisplay(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending<Note> { it.pinned }
    val inOrder = when (order) {
        SortOrder.NEWEST -> pinnedFirst
        SortOrder.ALPHABETICAL -> {
            // The rules of the user's language, as "é" next to "e"; SECONDARY ignores the case.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            pinnedFirst.thenBy(collator) { it.text }
        }
    }
    return sortedWith(inOrder.thenByDescending { it.id })
}
