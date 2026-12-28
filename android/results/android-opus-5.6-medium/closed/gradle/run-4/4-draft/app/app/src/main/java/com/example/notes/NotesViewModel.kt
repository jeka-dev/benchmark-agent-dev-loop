package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.SortOrder
import com.example.notes.data.SortOrderStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @param notes the notes, in the order given by [sortOrder] */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {

    /** What the screen shows, or null until it is loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, sortOrder ->
            NotesState(sortOrder.sort(notes), sortOrder)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds [text] as a note, trimmed. Returns false, and does nothing, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun togglePin(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.id) }
    }

    fun switchSortOrder() {
        viewModelScope.launch { sortOrderStore.switch() }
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
