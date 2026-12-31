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

/** @property notes in the order to show them */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {


    /** Null while the notes and their order are not loaded yet. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, sortOrder ->
            NotesState(sortOrder.sort(notes), sortOrder)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns false, and adds nothing, when the text is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun setPinned(note: Note, pinned: Boolean) {
        viewModelScope.launch { dao.setPinned(note.id, pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note) }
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
