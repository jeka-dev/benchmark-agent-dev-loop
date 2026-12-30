package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle

/** State of the screen. The form survives rotation, and the system killing the process. */
class BookmarksViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val store = BookmarkStore(application)

    private var bookmarks by mutableStateOf(store.all())

    var search by mutableStateOf(savedState[SEARCH] ?: "")
        private set

    /** The bookmarks of the list, in order. */
    val shownBookmarks by derivedStateOf { bookmarksToShow(bookmarks, search) }

    var title by mutableStateOf(savedState[TITLE] ?: "")
        private set

    var address by mutableStateOf(savedState[ADDRESS] ?: "")
        private set

    var isInvalid by mutableStateOf(savedState[INVALID] ?: false)
        private set

    fun changeTitle(value: String) {
        title = value
        savedState[TITLE] = value
    }

    fun changeAddress(value: String) {
        address = value
        savedState[ADDRESS] = value
    }

    fun changeSearch(value: String) {
        search = value
        savedState[SEARCH] = value
    }

    /** Fills the form from a shared text, replacing what it held. */
    fun receiveSharedText(text: String, subject: String?) {
        changeTitle(subject.orEmpty())
        changeAddress(findFirstAddress(text).orEmpty())
    }

    /** Returns the saved bookmark, or null when the form is not valid. */
    fun save(): Bookmark? {
        val draft = validateBookmark(title, address)
        val saved = draft?.let(store::add)
        if (saved != null) {
            bookmarks = bookmarks + saved
            changeTitle("")
            changeAddress("")
        }
        isInvalid = saved == null
        savedState[INVALID] = isInvalid
        return saved
    }

    fun toggleFavorite(bookmark: Bookmark) {
        val toggled = bookmark.copy(isFavorite = !bookmark.isFavorite)
        store.setFavorite(toggled.id, toggled.isFavorite)
        bookmarks = bookmarks.map { if (it.id == toggled.id) toggled else it }
    }

    fun delete(bookmark: Bookmark) {
        store.delete(bookmark.id)
        bookmarks = bookmarks.filter { it.id != bookmark.id }
    }

    override fun onCleared() = store.close()

    private companion object {
        const val TITLE = "title"
        const val ADDRESS = "address"
        const val SEARCH = "search"
        const val INVALID = "invalid"
    }
}
