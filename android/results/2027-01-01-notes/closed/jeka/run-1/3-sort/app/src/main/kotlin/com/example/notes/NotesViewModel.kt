package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(private val repository: NoteRepository) : ViewModel() {

    /** Null until the notes and the order are read. */
    val sortedNotes: StateFlow<SortedNotes?> =
        repository.sortedNotes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun switchSortOrder() {
        viewModelScope.launch { repository.switchSortOrder() }
    }

    fun add(text: String) {
        viewModelScope.launch { repository.add(text) }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch { repository.setPinned(note, !note.pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { repository.delete(note) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as NotesApplication
                NotesViewModel(NoteRepository(application.database.noteDao(), application.sortOrderStore))
            }
        }
    }
}
