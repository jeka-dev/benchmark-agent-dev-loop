package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [notes] are in the order to show, which is [sortOrder] with the pinned notes first. */
data class NotesState(
    val notes: List<Note> = emptyList(),
    val sortOrder: SortOrder = SortOrder.NEWEST,
)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {

    val state: StateFlow<NotesState> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, sortOrder ->
            NotesState(sortOrder.sort(notes), sortOrder)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesState())

    /** Adds the trimmed text as a note. Returns false, without adding anything, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.deleteById(note.id) }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun toggleSortOrder() {
        viewModelScope.launch { sortOrderStore.toggle() }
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
