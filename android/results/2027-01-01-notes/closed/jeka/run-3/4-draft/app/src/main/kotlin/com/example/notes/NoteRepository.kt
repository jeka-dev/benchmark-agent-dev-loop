package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

data class SortedNotes(val order: SortOrder, val notes: List<Note>)

/** The rules about notes, on top of their storage. */
class NoteRepository(private val dao: NoteDao, private val sortOrderStore: SortOrderStore) {

    /** The notes in the chosen order, the pinned ones first. */
    val notes: Flow<SortedNotes> = combine(dao.all(), sortOrderStore.order) { notes, order ->
        SortedNotes(order, notes.sortedFor(order))
    }.flowOn(Dispatchers.Default)

    /** Adds a note with the trimmed text, or does nothing if the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    /** Pins the note, or unpins it if it is pinned. */
    suspend fun togglePin(note: Note) = dao.setPinned(note.id, !note.pinned)

    suspend fun switchSortOrder() = sortOrderStore.switch()

    suspend fun delete(note: Note) = dao.delete(note.id)
}
