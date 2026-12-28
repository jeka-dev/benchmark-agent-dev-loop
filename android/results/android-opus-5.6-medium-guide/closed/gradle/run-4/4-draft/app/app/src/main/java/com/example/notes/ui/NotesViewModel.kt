package com.example.notes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.notes.data.Note
import com.example.notes.data.NotesRepository
import com.example.notes.data.SettingsRepository
import com.example.notes.data.SortOrder
import com.example.notes.data.sortedInOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The [notes] are already in the [sortOrder]. */
data class NotesUiState(val notes: List<Note>, val sortOrder: SortOrder)

class NotesViewModel(
    private val notesRepository: NotesRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    /** Null until both the notes and their order are loaded. */
    val uiState: StateFlow<NotesUiState?> =
        combine(notesRepository.notes, settingsRepository.sortOrder) { notes, order ->
            NotesUiState(notes.sortedInOrder(order), order)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(text: String) {
        viewModelScope.launch { notesRepository.add(text) }
    }

    fun togglePinned(note: Note) {
        viewModelScope.launch { notesRepository.setPinned(note, !note.pinned) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { notesRepository.delete(note) }
    }

    fun switchSortOrder() {
        viewModelScope.launch { settingsRepository.switchSortOrder() }
    }

    companion object {
        fun factory(
            notesRepository: NotesRepository,
            settingsRepository: SettingsRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { NotesViewModel(notesRepository, settingsRepository) }
        }
    }
}
