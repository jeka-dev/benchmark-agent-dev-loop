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

/** The notes, sorted in the given order. */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {

    /** Null until the notes and the order are loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.pinnedThenNewestFirst(), sortOrderStore.sortOrder) { notes, order ->
            NotesState(notes.sortedIn(order), order)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds a note with the trimmed text. Returns false, without adding anything, when the text is blank. */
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

    fun switchSortOrder() {
        viewModelScope.launch { sortOrderStore.switchToNext() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as NotesApplication
                NotesViewModel(application.database.noteDao(), application.sortOrderStore)
            }
        }
    }
}
