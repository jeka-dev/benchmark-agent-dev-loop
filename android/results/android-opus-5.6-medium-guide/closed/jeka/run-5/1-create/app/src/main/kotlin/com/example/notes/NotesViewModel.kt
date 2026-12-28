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

    /** The notes, the newest first. */
    val notes: StateFlow<List<Note>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Adds a note with the trimmed text. Returns false, without adding anything, when the text is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                NotesViewModel((this[APPLICATION_KEY] as NotesApplication).database.noteDao())
            }
        }
    }
}
