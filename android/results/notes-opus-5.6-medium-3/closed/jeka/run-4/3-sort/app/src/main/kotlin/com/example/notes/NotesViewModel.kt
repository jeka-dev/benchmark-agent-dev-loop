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

/** The notes, in the given order. */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(private val dao: NoteDao, private val sortOrderStore: SortOrderStore) : ViewModel() {

    /** Null until the notes and the order are loaded, so that the screen never shows a wrong order at start. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, order -> NotesState(notes.sortedBy(order), order) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Adds the text as a note, without its leading and trailing spaces.
     *
     * @return false if the text is blank: nothing is added.
     */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.deleteById(note.id) }
    }

    /** Pins the note, or unpins it when it is pinned. */
    fun togglePinned(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    /** Switches between the newest first and the alphabetical order. */
    fun toggleSortOrder() {
        viewModelScope.launch { sortOrderStore.toggle() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY])
                NotesViewModel(NotesDatabase.get(application).noteDao(), SortOrderStore(application.settings))
            }
        }
    }
}
