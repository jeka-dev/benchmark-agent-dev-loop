package com.example.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** The notes to show, sorted in the given order. */
data class SortedNotes(val order: SortOrder, val items: List<Note>)

/** The rules of the notes, independent of the user interface. */
class NoteRepository(private val dao: NoteDao, private val settings: SortSettings) {

    /** The pinned notes, then the others, each group in the order chosen by the user. */
    val notes: Flow<SortedNotes> =
        combine(settings.order, dao.observeAll()) { order, notes -> SortedNotes(order, order.sort(notes)) }
            .flowOn(Dispatchers.Default)

    suspend fun switchOrder() = settings.switchOrder()

    /** Adds a note without its leading and trailing spaces. Does nothing when the text is blank. */
    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(Note(text = trimmed))
    }

    suspend fun setPinned(note: Note, pinned: Boolean) = dao.setPinned(note.id, pinned)

    suspend fun delete(note: Note) = dao.delete(note.id)
}
