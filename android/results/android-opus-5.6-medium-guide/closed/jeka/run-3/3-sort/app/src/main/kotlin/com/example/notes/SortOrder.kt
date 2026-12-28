package com.example.notes

import android.icu.text.Collator

/** The order of the notes. The pinned ones come first in all of them. The names are stored: don't change them. */
enum class SortOrder {
    NEWEST,
    ALPHABETICAL;

    val next: SortOrder get() = entries[(ordinal + 1) % entries.size]

    fun sort(notes: List<Note>): List<Note> {
        val pinnedFirst = compareByDescending(Note::pinned)
        val newestFirst = compareByDescending(Note::id)
        return when (this) {
            NEWEST -> notes.sortedWith(pinnedFirst.then(newestFirst))
            ALPHABETICAL -> {
                // The alphabet of the user, where É is next to E. SECONDARY ignores case, but not accents
                val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
                val alphabetical = Comparator<Note> { a, b -> collator.compare(a.text, b.text) }
                notes.sortedWith(pinnedFirst.then(alphabetical).then(newestFirst))
            }
        }
    }
}
