package com.example.notes.data

import kotlinx.coroutines.flow.Flow

class NotesRepository(private val dao: NoteDao) {
    /** All the notes: the pinned ones, then the others, the newest first in each group. */
    val notes: Flow<List<Note>> = dao.observePinnedThenNewestFirst()

    /** Stores [text] without its surrounding whitespace; a blank text is ignored. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.deleteById(note.id)
}
