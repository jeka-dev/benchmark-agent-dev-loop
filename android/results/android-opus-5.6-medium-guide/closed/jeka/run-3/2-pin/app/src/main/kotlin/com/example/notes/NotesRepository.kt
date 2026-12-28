package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules about notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao) {

    /** The pinned ones, then the others, the newest first in each group. */
    val notes: Flow<List<Note>> = dao.observePinnedThenNewestFirst()

    /** Adds the trimmed text as a note, or does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.deleteById(note.id)
}
