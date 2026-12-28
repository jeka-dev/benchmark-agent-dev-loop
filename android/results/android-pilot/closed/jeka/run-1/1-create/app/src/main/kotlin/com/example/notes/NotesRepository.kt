package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules of the notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao) {

    /** All the notes, the newest first. */
    val notes: Flow<List<Note>> = dao.newestFirst()

    /** Adds a note, without the leading and trailing spaces of [text]. Does nothing when [text] is blank. */
    suspend fun add(text: String) {
        if (text.isNotBlank()) dao.insert(Note(text.trim()))
    }

    suspend fun delete(note: Note) = dao.delete(note.id)
}
