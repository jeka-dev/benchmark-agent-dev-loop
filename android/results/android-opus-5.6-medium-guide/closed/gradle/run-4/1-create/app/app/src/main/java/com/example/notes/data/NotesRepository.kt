package com.example.notes.data

import kotlinx.coroutines.flow.Flow

class NotesRepository(private val dao: NoteDao) {
    /** All the notes, the newest first. */
    val notes: Flow<List<Note>> = dao.observeNewestFirst()

    /** Stores [text] without its surrounding whitespace; a blank text is ignored. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun delete(note: Note) = dao.deleteById(note.id)
}
