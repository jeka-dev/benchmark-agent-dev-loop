package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the screen shows: the notes, in the order to show them, and the choice of that order. */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val settings: Settings,
) : ViewModel() {

    /** Null until the notes and the settings are loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), settings.sortOrder) { notes, order ->
            NotesState(notes.sortedFor(order), order)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds [text], trimmed, as a note. Returns false, and does nothing, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    /** Pins [note], or unpins it when it is pinned. */
    fun togglePin(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.id) }
    }

    fun switchSortOrder() {
        viewModelScope.launch { settings.switchSortOrder() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as NotesApplication
                NotesViewModel(application.database.noteDao(), application.settings)
            }
        }
    }
}
