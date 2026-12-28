package com.example.notes.data

import java.text.Normalizer

enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    val next: SortOrder
        get() = when (this) {
            NEWEST -> ALPHABETICAL
            ALPHABETICAL -> NEWEST
        }

    /** The pinned notes, then the others, each group in this order. */
    fun sort(notes: List<Note>): List<Note> = notes.sortedWith(
        when (this) {
            NEWEST -> pinnedFirst.thenByDescending { it.id }
            ALPHABETICAL -> pinnedFirst
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.text.withoutAccents() }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.text }
                .thenByDescending { it.id }
        },
    )
}

private val pinnedFirst = compareByDescending<Note> { it.pinned }

private val combiningMarks = Regex("\\p{Mn}+")

/** So that "École" is next to "Ecole", rather than after "Zoo". */
private fun String.withoutAccents() =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(combiningMarks, "")
