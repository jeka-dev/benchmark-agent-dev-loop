package com.example.notes

import java.text.Collator

enum class SortOrder {
    NEWEST,
    A_TO_Z;

    fun next(): SortOrder = entries[(ordinal + 1) % entries.size]
}

/**
 * Sorts notes that are already pinned first, then newest first, as [NoteDao] returns them.
 * The pinned notes stay first, and notes with the same text stay newest first.
 */
fun List<Note>.sortedBy(order: SortOrder): List<Note> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.A_TO_Z -> {
        // The order of the user's language, where "é" is next to "e". Secondary strength ignores case.
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        sortedWith(compareByDescending<Note> { it.pinned }.thenBy(collator) { it.text })
    }
}
