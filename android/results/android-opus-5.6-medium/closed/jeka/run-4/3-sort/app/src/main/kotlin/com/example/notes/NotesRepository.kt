package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** The notes, in the given order. */
data class SortedNotes(val order: SortOrder, val notes: List<Note>)

/** The rules of the notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao, private val sortOrderStore: SortOrderStore) {

    /** The pinned notes, then the others, in the chosen order in each group. */
    val sortedNotes: Flow<SortedNotes> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, order -> SortedNotes(order, order.sort(notes)) }
            .flowOn(Dispatchers.Default)

    /** Adds a note with the trimmed text, or does nothing when the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            dao.insert(Note(text = trimmed))
        }
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.delete(note.id)

    suspend fun switchSortOrder() = sortOrderStore.switch()
}
