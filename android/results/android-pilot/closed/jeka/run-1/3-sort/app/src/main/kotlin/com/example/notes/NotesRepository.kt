package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** All the notes, in the given order. */
data class SortedNotes(val order: SortOrder, val notes: List<Note>)

/** The rules of the notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao, private val settings: Settings) {

    /** All the notes: the pinned ones, then the others, each group in the chosen order. */
    val notes: Flow<SortedNotes> =
        combine(dao.all(), settings.sortOrder) { notes, order -> SortedNotes(order, order.sort(notes)) }
            .flowOn(Dispatchers.Default)

    /** Adds a note, without the leading and trailing spaces of [text]. Does nothing when [text] is blank. */
    suspend fun add(text: String) {
        if (text.isNotBlank()) dao.insert(Note(text.trim()))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.delete(note.id)

    suspend fun switchSortOrder() = settings.switchSortOrder()
}
