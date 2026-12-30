package com.example.bookmarks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch

/** What the screen shows. What is typed survives a rotation, and the end of the process. */
class BookmarksViewModel(
    private val repository: BookmarkRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val bookmarks = repository.bookmarks

    var title by mutableStateOf(savedState["title"] ?: "")
        private set
    var address by mutableStateOf(savedState["address"] ?: "")
        private set
    var search by mutableStateOf(savedState["search"] ?: "")
        private set
    var isInvalid by mutableStateOf(savedState["invalid"] ?: false)
        private set

    /** The deletions that can still be undone, the latest one at the end. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    fun changeTitle(value: String) {
        title = value
        savedState["title"] = value
    }

    fun changeAddress(value: String) {
        address = value
        savedState["address"] = value
    }

    fun changeSearch(value: String) {
        search = value
        savedState["search"] = value
    }

    /** Fills the fields with what another application sent. */
    fun fill(title: String?, address: String?) {
        changeTitle(title.orEmpty())
        changeAddress(address.orEmpty())
    }

    /** Saves the bookmark and empties the fields. Returns false when the bookmark is not valid. */
    fun save(): Boolean {
        val bookmark = newBookmark(title, address)
        if (bookmark != null) {
            repository.save(bookmark)
            changeTitle("")
            changeAddress("")
        }
        isInvalid = bookmark == null
        savedState["invalid"] = isInvalid
        return bookmark != null
    }

    fun toggleFavorite(bookmark: Bookmark) =
        repository.setFavorite(bookmark.id, !bookmark.isFavorite)

    fun delete(bookmark: Bookmark) {
        viewModelScope.launch {
            repository.delete(bookmark.id)?.let { deletions += it }
        }
    }

    /** Brings the bookmark back. The previous deletion can then be undone in turn. */
    fun undo(deletion: Deletion) {
        deletions -= deletion
        repository.restore(deletion)
    }

    /** Gives up undoing this deletion, and the previous ones. */
    fun forget(deletion: Deletion) {
        deletions = deletions.drop(deletions.indexOf(deletion) + 1)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as BookmarksApplication
                BookmarksViewModel(application.repository, createSavedStateHandle())
            }
        }
    }
}
