package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules about notes, on top of their storage. */
class NoteRepository(private val dao: NoteDao) {

    /** The pinned notes, then the others, the newest first in each group. */
    val notes: Flow<List<Note>> = dao.pinnedThenNewestFirst()

    /** Adds a note with the trimmed text, or does nothing if the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    /** Pins the note, or unpins it if it is pinned. */
    suspend fun togglePin(note: Note) = dao.setPinned(note.id, !note.pinned)

    suspend fun delete(note: Note) = dao.delete(note.id)
}
