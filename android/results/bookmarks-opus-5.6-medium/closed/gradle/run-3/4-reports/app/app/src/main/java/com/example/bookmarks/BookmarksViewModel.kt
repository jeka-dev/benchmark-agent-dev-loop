package com.example.bookmarks

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(
    private val store: BookmarkStore,
    savedState: SavedStateHandle,
) : ViewModel() {

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }

    /** True from a refused bookmark to the next one saved. */
    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    var search by savedState.saveable { mutableStateOf("") }

    private var bookmarks by mutableStateOf(store.all())

    val shownBookmarks by derivedStateOf { shownBookmarks(bookmarks, search) }

    /** The deletions which can still be undone, from the oldest one to the last one. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    /** Number of times another application filled the fields, for the screen to notice each of them. */
    var receivedCount by mutableIntStateOf(0)
        private set

    fun save() {
        val draft = validDraft(title, address)
        invalid = draft == null
        if (draft != null) {
            store.save(draft)
            bookmarks = store.all()
            title = ""
            address = ""
        }
    }

    fun toggleFavorite(bookmark: Bookmark) {
        store.setFavorite(bookmark, !bookmark.favorite)
        bookmarks = store.all()
    }

    fun delete(bookmark: Bookmark) {
        deletions += deletionOf(bookmark, bookmarks)
        store.delete(bookmark)
        bookmarks = store.all()
    }

    fun undoLastDeletion() {
        val deletion = deletions.lastOrNull() ?: return
        store.undo(deletion)
        deletions = deletions.dropLast(1)
        bookmarks = store.all()
    }

    fun forgetDeletions() {
        deletions = emptyList()
    }

    /** Fills the fields with a text shared by another application, without saving anything. */
    fun receiveText(subject: String?, text: String?) =
        fill(subject.orEmpty().trim(), text?.let(::firstWebAddress).orEmpty())

    /** Fills the fields with the parameters of a link, without saving anything. */
    fun receiveLink(title: String?, url: String?) = fill(title.orEmpty(), url.orEmpty())

    private fun fill(title: String, address: String) {
        this.title = title
        this.address = address
        receivedCount++
    }

    override fun onCleared() = store.close()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                BookmarksViewModel(BookmarkStore(checkNotNull(this[APPLICATION_KEY])), createSavedStateHandle())
            }
        }
    }
}
