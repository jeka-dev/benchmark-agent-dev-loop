package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The notes, in the given order. */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(private val dao: NoteDao, private val settings: SettingsStore) : ViewModel() {

    /** What to show, or `null` until the notes and the sort order are loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), settings.sortOrder) { notes, order -> NotesState(order.sort(notes), order) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun switchSortOrder() {
        viewModelScope.launch { settings.switchSortOrder() }
    }

    /** Adds the trimmed text as a note. Returns `false`, without adding anything, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    /** Pins the note, or unpins it when it is pinned. */
    fun togglePinned(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.id) }
    }
}
