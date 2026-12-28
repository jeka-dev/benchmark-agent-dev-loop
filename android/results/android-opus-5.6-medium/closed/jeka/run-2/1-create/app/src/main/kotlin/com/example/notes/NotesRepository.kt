package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules of the notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao) {

    /** The notes, the newest first. */
    val notes: Flow<List<Note>> = dao.observeNewestFirst()

    /** Adds the text as a note, without its leading and trailing spaces. Does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            dao.insert(Note(trimmed))
        }
    }

    suspend fun delete(note: Note) = dao.delete(note.id)
}
