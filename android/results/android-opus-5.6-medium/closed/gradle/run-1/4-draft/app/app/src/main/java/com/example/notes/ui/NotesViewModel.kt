package com.example.notes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.notes.NotesApplication
import com.example.notes.data.Note
import com.example.notes.data.NoteDao
import com.example.notes.data.SettingsRepository
import com.example.notes.data.SortOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property notes the notes, in display order */
data class NotesUiState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val dao: NoteDao,
    private val settings: SettingsRepository,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    /** Null until the notes and the settings are loaded. */
    val uiState: StateFlow<NotesUiState?> =
        combine(dao.observeAll(), settings.sortOrder) { notes, order -> NotesUiState(order.sort(notes), order) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds the trimmed [text] as a note. Returns false, without adding anything, when it is blank. */
    fun add(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        writeScope.launch { dao.insert(Note(text = trimmed)) }
        return true
    }

    fun delete(note: Note) {
        writeScope.launch { dao.deleteById(note.id) }
    }

    fun togglePinned(note: Note) {
        writeScope.launch { dao.setPinned(note.id, !note.pinned) }
    }

    fun switchSortOrder() {
        writeScope.launch { settings.switchSortOrder() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as NotesApplication
                NotesViewModel(application.database.noteDao(), application.settings, application.writeScope)
            }
        }
    }
}
