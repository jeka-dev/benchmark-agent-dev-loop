package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the screen shows: the [notes], sorted in this [order]. */
data class NotesState(val notes: List<Note>, val order: NoteOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val orderStore: NoteOrderStore,
) : ViewModel() {

    /** Null until the notes and their order are loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), orderStore.order) { notes, order -> NotesState(order.sort(notes), order) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Adds a note with the trimmed [input]. Does nothing if it is blank.
     *
     * @return true if the note is added, so the field must be emptied.
     */
    fun add(input: String): Boolean {
        val text = input.trim()
        if (text.isEmpty()) return false
        write { dao.insert(Note(text = text)) }
        return true
    }

    fun switchOrder() = write { orderStore.switch() }

    /** Pins the note, or unpins it if it is pinned. */
    fun togglePin(note: Note) = write { dao.setPinned(note.id, !note.pinned) }

    fun delete(note: Note) = write { dao.delete(note.id) }

    /** A write that has started completes, even if the user leaves the screen meanwhile. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }
}
