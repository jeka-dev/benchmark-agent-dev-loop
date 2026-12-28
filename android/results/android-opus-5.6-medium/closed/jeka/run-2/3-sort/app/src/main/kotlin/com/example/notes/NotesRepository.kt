package com.example.notes

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The notes, already in the given order. */
data class SortedNotes(val notes: List<Note> = emptyList(), val order: SortOrder = SortOrder.NEWEST)

/** The rules of the notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao, private val sortOrderStore: SortOrderStore) {

    /** The pinned notes, then the others, in the chosen order in each group. */
    val sortedNotes: Flow<SortedNotes> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, order -> SortedNotes(order.sort(notes), order) }

    /** Adds the text as a note, without its leading and trailing spaces. Does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            dao.insert(Note(trimmed))
        }
    }

    suspend fun delete(note: Note) = dao.delete(note.id)

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun switchSortOrder() = sortOrderStore.switch()
}
