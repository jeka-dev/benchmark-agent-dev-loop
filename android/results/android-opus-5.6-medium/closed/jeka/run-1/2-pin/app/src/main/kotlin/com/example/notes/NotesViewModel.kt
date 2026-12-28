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

class NotesViewModel(private val dao: NoteDao) : ViewModel() {

    /** The notes, the pinned ones first, then the newest first, or null until they are loaded. */
    val notes: StateFlow<List<Note>?> = dao.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds the trimmed text as a note. Returns false, without adding anything, when it is blank. */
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
        viewModelScope.launch { dao.deleteById(note.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                NotesViewModel((this[APPLICATION_KEY] as NotesApplication).database.noteDao())
            }
        }
    }
}
