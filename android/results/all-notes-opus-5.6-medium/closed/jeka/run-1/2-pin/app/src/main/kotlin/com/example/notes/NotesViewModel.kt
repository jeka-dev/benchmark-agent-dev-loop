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

    /** The pinned notes, then the others, the newest first in each group, or null until they are loaded. */
    val notes: StateFlow<List<Note>?> =
        repository.notes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
            initializer { NotesViewModel((this[APPLICATION_KEY] as NotesApplication).repository) }
        }
    }
}
