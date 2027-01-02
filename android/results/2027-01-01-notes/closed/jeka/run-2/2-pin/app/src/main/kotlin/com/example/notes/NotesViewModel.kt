package com.example.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotesViewModel(private val dao: NoteDao) : ViewModel() {

    /** The notes, in the order of the list. Null until they are loaded. */
    val notes: StateFlow<List<Note>?> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Adds a note with the trimmed [input]. Does nothing if it is blank.
     *
     * @return true if the note is added, so the field must be emptied.
     */
    fun add(input: String): Boolean {
        val text = input.trim()
        if (text.isEmpty()) return false
        write { dao.insert(Note(text = text)) }
        return true
    }

    /** Pins the note, or unpins it if it is pinned. */
    fun togglePin(note: Note) = write { dao.setPinned(note.id, !note.pinned) }

    fun delete(note: Note) = write { dao.delete(note.id) }

    /** A write that has started completes, even if the user leaves the screen meanwhile. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }
}
