package com.example.notes

import java.text.Collator

/** The names of the values are stored: they must not change. */
enum class SortOrder {
    NEWEST,
    A_TO_Z;

    fun next() = if (this == NEWEST) A_TO_Z else NEWEST
}

/**
 * Sorts notes that [NoteDao.observeAll] returned, so already pinned first and newest first.
 * The notes whose texts are the same, ignoring case, remain in that order.
 */
fun List<Note>.sortedFor(order: SortOrder): List<Note> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.A_TO_Z -> {
        // Follows the language of the user: "Éclair" is next to "Eclair", and not after "Zoo".
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        sortedWith(compareByDescending<Note> { it.pinned }.thenBy(collator) { it.text })
    }
}
