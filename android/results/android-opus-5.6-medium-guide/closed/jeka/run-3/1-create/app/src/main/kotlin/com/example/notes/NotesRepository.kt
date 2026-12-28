package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules about notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao) {

    /** The newest first. */
    val notes: Flow<List<Note>> = dao.observeNewestFirst()

    /** Adds the trimmed text as a note, or does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun delete(note: Note) = dao.deleteById(note.id)
}
