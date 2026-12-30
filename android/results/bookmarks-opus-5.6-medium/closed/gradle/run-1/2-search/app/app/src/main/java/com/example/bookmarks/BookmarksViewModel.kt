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

    private val _sharedTexts = Channel<Unit>(Channel.CONFLATED)

    /** Emits when the fields have been filled from another application. */
    val sharedTexts = _sharedTexts.receiveAsFlow()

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

    fun delete(bookmark: Bookmark) = store.delete(bookmark.id)

    fun receive(subject: String?, text: String?) {
        title = subject.orEmpty()
        address = text?.let(::firstWebAddress).orEmpty()
        _sharedTexts.trySend(Unit)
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
