package com.example.bookmarks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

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

    /** Fills the fields with a text shared by another application. */
    fun receive(text: String, subject: String?) {
        changeTitle(subject.orEmpty())
        changeAddress(firstWebAddress(text).orEmpty())
    }

    /** Saves the bookmark and empties the fields. Returns false when the bookmark is not valid. */
    fun save(): Boolean {
        val bookmark = newBookmark(title, address)
        if (bookmark != null) {
            repository.add(bookmark)
            changeTitle("")
            changeAddress("")
        }
        isInvalid = bookmark == null
        savedState["invalid"] = isInvalid
        return bookmark != null
    }

    fun toggleFavorite(bookmark: Bookmark) =
        repository.setFavorite(bookmark.id, !bookmark.isFavorite)

    fun delete(bookmark: Bookmark) = repository.delete(bookmark.id)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as BookmarksApplication
                BookmarksViewModel(application.repository, createSavedStateHandle())
            }
        }
    }
}
