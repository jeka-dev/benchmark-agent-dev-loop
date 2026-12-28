package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules of the notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao) {

    /** The pinned notes, then the others, the newest first in each group. */
    val notes: Flow<List<Note>> = dao.observePinnedThenNewestFirst()

    /** Adds the text as a note, without its leading and trailing spaces. Does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            dao.insert(Note(trimmed))
        }
    }

    suspend fun delete(note: Note) = dao.delete(note.id)

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)
}
