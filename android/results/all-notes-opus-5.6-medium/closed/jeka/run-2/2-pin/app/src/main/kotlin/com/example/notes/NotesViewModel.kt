package com.example.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(
    private val dao: NoteDao,
    savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    /** The content of the text field. It survives the recreation of the process. */
    var draft: String by savedState.saveable { mutableStateOf("") }
        private set

    /** The pinned notes, then the others, the newest first in each group. */
    val notes: StateFlow<List<Note>> = dao.observePinnedThenNewestFirst()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onDraftChange(text: String) {
        draft = text
    }

    fun addNote() {
        val text = draft.trim()
        if (text.isEmpty()) return
        draft = ""
        viewModelScope.launch { dao.insert(Note(text = text)) }
    }

    fun togglePinned(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch { dao.deleteById(note.id) }
    }
}
