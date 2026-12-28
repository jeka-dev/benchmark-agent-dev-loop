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

class NotesViewModel(private val repository: NotesRepository) : ViewModel() {

    /** Null until the notes and their order are loaded. */
    val notes: StateFlow<SortedNotes?> =
        repository.notes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(text: String) = write { repository.add(text) }

    fun setPinned(note: Note, pinned: Boolean) = write { repository.setPinned(note, pinned) }

    fun delete(note: Note) = write { repository.delete(note) }

    fun switchSortOrder() = write { repository.switchSortOrder() }

    /** Once started, a write completes even if the screen is closed meanwhile. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NotesViewModel((this[APPLICATION_KEY] as NotesApplication).repository) }
        }
    }
}
