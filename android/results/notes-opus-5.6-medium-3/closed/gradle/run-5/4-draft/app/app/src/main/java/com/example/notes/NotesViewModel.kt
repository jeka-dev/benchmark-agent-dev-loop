package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The [notes] to show, already in the [sortOrder]. */
data class NotesUiState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val sortOrderStore: SortOrderStore,
) : ViewModel() {

    /** Null until the notes and their order are loaded. */
    val uiState: StateFlow<NotesUiState?> =
        combine(dao.observePinnedThenNewestFirst(), sortOrderStore.sortOrder) { notes, sortOrder ->
            NotesUiState(notes.sortedBy(sortOrder), sortOrder)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds the trimmed [text] as a note. Returns false, and adds nothing, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        write { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) = write { dao.delete(note.id) }

    fun togglePinned(note: Note) = write { dao.setPinned(note.id, !note.pinned) }

    fun switchSortOrder() = write { sortOrderStore.switchToNext() }

    /** Closing the screen must not cancel a change the user has already made. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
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
