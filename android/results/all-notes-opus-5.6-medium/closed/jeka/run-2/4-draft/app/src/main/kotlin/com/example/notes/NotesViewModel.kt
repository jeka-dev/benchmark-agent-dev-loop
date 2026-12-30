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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The sort order is null until the stored data is loaded. The notes are in this order. */
data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val sortOrder: SortOrder? = null,
)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
    savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    /** The content of the text field. It survives the recreation of the process. */
    var draft: String by savedState.saveable { mutableStateOf("") }
        private set

    val uiState: StateFlow<NotesUiState> =
        combine(dao.observeAll(), sortOrderStore.sortOrder) { notes, order ->
            NotesUiState(order.sort(notes), order)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun onDraftChange(text: String) {
        draft = text
    }

    fun addNote() {
        val text = draft.trim()
        if (text.isEmpty()) return
        draft = ""
        viewModelScope.launch { dao.insert(Note(text = text)) }
    }

    fun toggleSortOrder() {
        viewModelScope.launch { sortOrderStore.toggle() }
    }

    fun togglePinned(note: Note) {
        viewModelScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch { dao.deleteById(note.id) }
    }
}
