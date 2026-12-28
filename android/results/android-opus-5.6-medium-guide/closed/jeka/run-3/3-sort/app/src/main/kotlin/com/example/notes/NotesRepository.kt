package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** The notes, in the given order. */
data class SortedNotes(val notes: List<Note>, val order: SortOrder)

/** The rules about notes, on top of their storage. */
class NotesRepository(private val dao: NoteDao, private val settings: Settings) {

    /** The pinned notes, then the others, each group in the order chosen by the user. */
    val sortedNotes: Flow<SortedNotes> =
        combine(dao.observeAll(), settings.sortOrder) { notes, order -> SortedNotes(order.sort(notes), order) }
            .flowOn(Dispatchers.Default)

    /** Adds the trimmed text as a note, or does nothing if it is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.deleteById(note.id)

    suspend fun switchSortOrder() = settings.switchSortOrder()
}
