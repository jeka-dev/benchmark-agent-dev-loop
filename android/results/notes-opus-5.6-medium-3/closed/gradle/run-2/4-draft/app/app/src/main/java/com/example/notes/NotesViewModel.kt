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

/** The notes in the order of display, and the [sortOrder] they are in. */
data class NotesState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val settings: NotesSettings,
) : ViewModel() {

    /** The content of the screen, or null until it is loaded. */
    val state: StateFlow<NotesState?> =
        combine(dao.observeAll(), settings.sortOrder) { notes, order ->
            NotesState(notes.sortedIn(order), order)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds [text], trimmed, as a note. Returns false, and does nothing, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        write { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) = write { dao.delete(note.id) }

    fun setPinned(note: Note, pinned: Boolean) = write { dao.setPinned(note.id, pinned) }

    fun switchSortOrder() = write { settings.switchSortOrder() }

    /** Completes the write even when the screen is closed right after the click. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) { block() }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as NotesApplication
                NotesViewModel(application.database.noteDao(), application.settings)
            }
        }
    }
}
