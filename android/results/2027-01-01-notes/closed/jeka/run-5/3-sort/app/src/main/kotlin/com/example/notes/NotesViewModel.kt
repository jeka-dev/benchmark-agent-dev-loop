package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [notes] are in the order to display: the pinned ones, then the others, each group in the [sortOrder]. */
data class NotesUiState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {

    /** Null until the notes and the order are loaded. */
    val uiState: StateFlow<NotesUiState?> =
        combine(dao.observePinnedThenNewestFirst(), sortOrderStore.sortOrder) { notes, order ->
            NotesUiState(notes.sortedFor(order), order)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds the trimmed text as a note. Returns false, and does nothing, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun switchSortOrder() {
        viewModelScope.launch { sortOrderStore.switch() }
    }

    fun setPinned(note: Note, pinned: Boolean) {
        viewModelScope.launch { dao.setPinned(note.id, pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { dao.deleteById(note.id) }
    }
}
