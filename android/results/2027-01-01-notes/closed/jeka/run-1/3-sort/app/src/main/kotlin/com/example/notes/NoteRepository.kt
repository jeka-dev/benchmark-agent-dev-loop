package com.example.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The notes, and the order they are in. */
data class SortedNotes(val notes: List<Note>, val order: SortOrder)

/** The rules about notes, independent of Android. */
class NoteRepository(private val dao: NoteDao, private val sortOrderStore: SortOrderStore) {

    val sortedNotes: Flow<SortedNotes> =
        combine(dao.all(), sortOrderStore.sortOrder) { notes, order -> SortedNotes(order.sort(notes), order) }

    suspend fun switchSortOrder() = sortOrderStore.switch()

    /** Adds the trimmed text as a note, or does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.delete(note.id)
}
