package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules of the notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao) {

    /** The notes, the newest first. */
    val notes: Flow<List<Note>> = dao.observeNewestFirst()

    /** Adds a note with the trimmed text, or does nothing when the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            dao.insert(Note(text = trimmed))
        }
    }

    suspend fun delete(note: Note) = dao.delete(note.id)
}
