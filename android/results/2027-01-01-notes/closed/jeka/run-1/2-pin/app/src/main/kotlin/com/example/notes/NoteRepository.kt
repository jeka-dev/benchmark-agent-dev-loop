package com.example.notes

import kotlinx.coroutines.flow.Flow

/** The rules about notes, independent of Android. */
class NoteRepository(private val dao: NoteDao) {

    val notes: Flow<List<Note>> = dao.pinnedThenNewestFirst()

    /** Adds the trimmed text as a note, or does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.delete(note.id)
}
