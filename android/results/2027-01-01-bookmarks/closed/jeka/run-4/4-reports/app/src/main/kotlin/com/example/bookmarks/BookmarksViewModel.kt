package com.example.bookmarks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(
    savedState: SavedStateHandle,
    private val dao: BookmarkDao,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }

    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    var search by savedState.saveable { mutableStateOf("") }

    private var deletions by mutableStateOf(emptyList<Deletion>())
    private var undoTimeout: Job? = null
    val canUndoDeletion get() = deletions.isNotEmpty()

    /** All of them, or `null` until they are read. */
    val bookmarks: StateFlow<List<Bookmark>?> = dao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun propose(draft: BookmarkDraft) {
        title = draft.title
        address = draft.address
    }

    /** Returns `false` if the bookmark is not valid. */
    fun save(): Boolean {
        val draft = BookmarkDraft(title, address).normalizedOrNull()
        isInvalid = draft == null
        if (draft == null) return false
        writeScope.launch { dao.save(draft) }
        title = ""
        address = ""
        return true
    }

    fun toggleFavorite(bookmark: Bookmark) {
        writeScope.launch { dao.setFavorite(bookmark.id, !bookmark.favorite) }
    }

    fun delete(bookmark: Bookmark) {
        // A second press may come before the list is refreshed
        if (deletions.any { it.bookmark.id == bookmark.id }) return
        val newestId = bookmarks.value?.maxOfOrNull { it.id } ?: bookmark.id
        deletions += Deletion(bookmark, newestId)
        writeScope.launch { dao.delete(bookmark.id) }
        undoTimeout?.cancel()
        undoTimeout = viewModelScope.launch {
            delay(UNDO_MILLIS)
            deletions = emptyList()
        }
    }

    /** Undoes the last deletion. The former ones can be undone next, if they are recent. */
    fun undoDeletion() {
        val deletion = deletions.lastOrNull() ?: return
        deletions = deletions.dropLast(1)
        writeScope.launch { dao.undo(deletion) }
    }

    companion object {
        /** More than the 5 seconds required, to leave time to those who use a screen reader. */
        private const val UNDO_MILLIS = 10_000L

        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as BookmarksApplication
                BookmarksViewModel(
                    createSavedStateHandle(),
                    application.database.bookmarkDao(),
                    application.writeScope,
                )
            }
        }
    }
}
