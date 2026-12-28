package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The notes, already sorted in the given order. */
data class NotesState(val notes: List<Note>, val order: SortOrder)

class NotesViewModel(private val dao: NoteDao, private val sortOrderStore: SortOrderStore) : ViewModel() {

    /** Null until the notes and the order are loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.all(), sortOrderStore.order) { notes, order -> NotesState(notes.sortedBy(order), order) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds the trimmed text as a note. Returns false, without adding anything, when the text is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.id) }
    }

    /** Pins the note, or unpins it when it is pinned. */
    fun togglePin(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun toggleSortOrder() {
        viewModelScope.launch { sortOrderStore.toggle() }
    }
}
