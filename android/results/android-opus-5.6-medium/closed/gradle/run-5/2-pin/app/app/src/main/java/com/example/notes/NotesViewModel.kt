package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotesViewModel(private val dao: NoteDao) : ViewModel() {

    /** The pinned notes, then the others, the newest first in each group. */
    val notes: StateFlow<List<Note>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Adds [text], trimmed, as a note. Returns false, and does nothing, when it is blank.
     */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        write { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun togglePinned(note: Note) = write { dao.setPinned(note.id, !note.pinned) }

    fun delete(note: Note) = write { dao.deleteById(note.id) }

    /** A write that has started completes even if the screen is closed right after. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) { block() }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY]) as NotesApplication
                NotesViewModel(application.database.noteDao())
            }
        }
    }
}
