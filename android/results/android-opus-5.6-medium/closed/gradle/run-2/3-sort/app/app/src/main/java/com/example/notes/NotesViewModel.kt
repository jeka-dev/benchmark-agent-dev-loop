package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(
    private val dao: NoteDao,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    val notes: StateFlow<List<Note>> = dao.observePinnedThenNewest()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The content of the text field, kept when the system recreates the process. */
    var draft: String by mutableStateOf(savedState[DRAFT_KEY] ?: "")
        private set

    fun onDraftChange(text: String) {
        draft = text
        savedState[DRAFT_KEY] = text
    }

    fun addNote() {
        val text = draft.trim()
        if (text.isEmpty()) return
        onDraftChange("")
        viewModelScope.launch { dao.insert(Note(text = text)) }
    }

    fun togglePinned(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch { dao.deleteById(note.id) }
    }

    companion object {
        private const val DRAFT_KEY = "draft"

        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as NotesApplication
                NotesViewModel(application.database.noteDao(), createSavedStateHandle())
            }
        }
    }
}
