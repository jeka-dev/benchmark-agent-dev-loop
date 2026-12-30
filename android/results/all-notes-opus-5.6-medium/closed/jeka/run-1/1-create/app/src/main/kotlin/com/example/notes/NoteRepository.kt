package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules of the notes, independent of the user interface. */
class NoteRepository(private val dao: NoteDao) {

    /** The notes, the newest first. */
    val notes: Flow<List<Note>> = dao.observeNewestFirst()

    /** Adds a note without its leading and trailing spaces. Does nothing when the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun delete(note: Note) = dao.delete(note.id)
}
