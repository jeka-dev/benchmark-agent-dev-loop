package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules of the notes, independent of the user interface. */
class NoteRepository(private val dao: NoteDao) {

    /** The pinned notes, then the others, the newest first in each group. */
    val notes: Flow<List<Note>> = dao.observePinnedThenNewestFirst()

    /** Adds a note without its leading and trailing spaces. Does nothing when the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.delete(note.id)
}
