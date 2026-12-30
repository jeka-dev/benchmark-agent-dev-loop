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

    /** The pinned notes then the others, the newest first in each group, or null until they are loaded. */
    val notes: StateFlow<List<Note>?> = dao.observePinnedThenNewestFirst()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds [text], trimmed, as a note. Returns false, and does nothing, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        write { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) = write { dao.delete(note.id) }

    fun setPinned(note: Note, pinned: Boolean) = write { dao.setPinned(note.id, pinned) }

    /** Completes the write even when the screen is closed right after the click. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) { block() }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                NotesViewModel((this[APPLICATION_KEY] as NotesApplication).database.noteDao())
            }
        }
    }
}
