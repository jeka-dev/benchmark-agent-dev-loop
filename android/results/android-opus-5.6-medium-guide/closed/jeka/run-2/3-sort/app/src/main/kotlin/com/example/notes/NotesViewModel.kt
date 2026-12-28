package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the screen shows: [notes] are already in the order given by [sortOrder]. */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {

    /** Null until the notes and the order are loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, order -> NotesState(notes.sortedBy(order), order) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Adds a note, without the leading and trailing spaces of [text].
     * Returns false, without adding anything, when [text] is blank.
     */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    /** Pins the note, or unpins it when it is already pinned. */
    fun togglePin(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun toggleSortOrder() {
        viewModelScope.launch { sortOrderStore.toggle() }
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.id) }
    }
}
