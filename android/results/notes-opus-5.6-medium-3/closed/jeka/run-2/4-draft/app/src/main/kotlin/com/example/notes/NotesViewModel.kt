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

/** @property notes the notes, in the order to show */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {

    /** Null until the notes and the order are loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, order -> NotesState(order.sort(notes), order) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds the trimmed text as a note. Returns false, without adding anything, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note) }
    }

    fun togglePinned(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun switchSortOrder() {
        viewModelScope.launch { sortOrderStore.switchToNext() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY]) as NotesApplication
                NotesViewModel(application.database.noteDao(), application.sortOrderStore)
            }
        }
    }
}
