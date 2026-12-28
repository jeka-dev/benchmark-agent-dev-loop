package com.example.notes.data

import java.text.Collator

enum class SortOrder {
    NEWEST,
    ALPHABETICAL,
    ;

    fun next(): SortOrder = when (this) {
        NEWEST -> ALPHABETICAL
        ALPHABETICAL -> NEWEST
    }
}

/** The pinned notes, then the others, each group in the given [order]. */
fun List<Note>.sortedInOrder(order: SortOrder): List<Note> {
    val pinnedFirst = compareByDescending<Note> { it.pinned }
    val inGroup = when (order) {
        SortOrder.NEWEST -> pinnedFirst
        SortOrder.ALPHABETICAL -> {
            // The alphabetical order of the user's language: "Éclair" is among the E's.
            // SECONDARY ignores the case, but not the accents.
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            pinnedFirst.thenBy(collator) { it.text }
        }
    }
    return sortedWith(inGroup.thenByDescending { it.id })
}
