package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules about notes, on top of their storage. */
class NoteRepository(private val dao: NoteDao) {

    /** All the notes, the newest first. */
    val notes: Flow<List<Note>> = dao.newestFirst()

    /** Adds a note with the trimmed text, or does nothing if the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun delete(note: Note) = dao.delete(note.id)
}
