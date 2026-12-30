package com.example.bookmarks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(
    private val store: BookmarkStore,
    savedState: SavedStateHandle,
) : ViewModel() {
    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }
    var search by savedState.saveable { mutableStateOf("") }
    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    val bookmarks = store.bookmarks

    /** The deletions which can be undone, the latest last. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    private val _filledFields = Channel<Unit>(Channel.CONFLATED)

    /** Emits when the fields have been filled from another application. */
    val filledFields = _filledFields.receiveAsFlow()

    /** Returns whether the bookmark has been saved. */
    fun save(): Boolean {
        val bookmark = newBookmarkOrNull(title, address)
        isInvalid = bookmark == null
        if (bookmark == null) return false
        store.add(bookmark)
        title = ""
        address = ""
        return true
    }

    fun toggleFavorite(bookmark: Bookmark) =
        store.setFavorite(bookmark.id, !bookmark.isFavorite)

    fun delete(bookmark: Bookmark) {
        val current = bookmarks.value
        // A second press may come before the bookmark leaves the screen.
        val deleted = current.find { it.id == bookmark.id } ?: return
        deletions += Deletion(deleted, newestId = current.maxOf { it.id })
        store.delete(deleted.id)
    }

    /** Undoes the latest deletion. The ones before it can still be undone. */
    fun undoDeletion() {
        val deletion = deletions.lastOrNull() ?: return
        deletions = deletions.dropLast(1)
        store.restore(deletion)
    }

    fun forgetDeletions() {
        deletions = emptyList()
    }

    /** Fills the fields on behalf of another application. Nothing is saved. */
    fun fill(title: String?, address: String?) {
        this.title = title.orEmpty()
        this.address = address.orEmpty()
        _filledFields.trySend(Unit)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as BookmarksApplication
                BookmarksViewModel(application.store, createSavedStateHandle())
            }
        }
    }
}
