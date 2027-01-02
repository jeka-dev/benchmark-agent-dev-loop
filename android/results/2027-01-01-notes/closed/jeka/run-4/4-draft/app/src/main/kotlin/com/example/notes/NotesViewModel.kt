package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The notes, in the order to show them. */
data class NotesState(
    val notes: List<Note> = emptyList(),
    val sortOrder: SortOrder = SortOrder.NEWEST,
)

class NotesViewModel(private val dao: NoteDao, private val sortOrderStore: SortOrderStore) : ViewModel() {

    val state: StateFlow<NotesState> =
        combine(dao.pinnedThenNewestFirst(), sortOrderStore.sortOrder) { notes, sortOrder ->
            NotesState(notes.sortedBy(sortOrder), sortOrder)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesState())

    /** Switches to the other order. */
    fun toggleSortOrder() {
        viewModelScope.launch { sortOrderStore.toggle() }
    }

    /** Adds the trimmed text as a note. Does nothing, and returns false, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    /** Pins the note, or unpins it when it is pinned. */
    fun togglePin(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.id) }
    }
}
