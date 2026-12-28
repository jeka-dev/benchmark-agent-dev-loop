package com.example.notes

import java.text.Normalizer

/** The order of the notes. The [key] is stored on phones: do not change it. */
enum class SortOrder(val key: String) {
    NEWEST("newest"),
    ALPHABETICAL("alphabetical");

    fun next(): SortOrder = if (this == NEWEST) ALPHABETICAL else NEWEST

    companion object {
        /** The newest first when nothing is stored, or something unknown. */
        fun ofKey(key: String?): SortOrder = entries.find { it.key == key } ?: NEWEST
    }
}

/** The pinned notes, then the others, each group in the given order. */
fun List<Note>.sortedIn(order: SortOrder): List<Note> {
    val newestFirst = compareByDescending(Note::pinned).thenByDescending(Note::id)
    return when (order) {
        SortOrder.NEWEST -> sortedWith(newestFirst)
        SortOrder.ALPHABETICAL -> {
            val letters = associate { it.id to it.text.withoutAccents() }
            sortedWith(
                compareByDescending(Note::pinned)
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { letters.getValue(it.id) }
                    .then(newestFirst),
            )
        }
    }
}

private val ACCENTS = Regex("\\p{Mn}+")

/** So that "Été" is among the E, and not after the Z. */
private fun String.withoutAccents() = Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACCENTS, "")
