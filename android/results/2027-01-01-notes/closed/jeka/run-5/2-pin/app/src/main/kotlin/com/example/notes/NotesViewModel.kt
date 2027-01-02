package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(private val dao: NoteDao) : ViewModel() {

    /** The pinned notes, then the others, the newest first in each group. */
    val notes: StateFlow<List<Note>> = dao.observePinnedThenNewestFirst()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Adds the trimmed text as a note. Returns false, and does nothing, when it is blank. */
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
        viewModelScope.launch { dao.deleteById(note.id) }
    }
}
