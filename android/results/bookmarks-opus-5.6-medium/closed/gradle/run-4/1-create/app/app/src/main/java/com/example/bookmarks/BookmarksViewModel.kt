package com.example.bookmarks

import android.app.Application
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

    var bookmarks by mutableStateOf(store.all())
        private set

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

    /** Fills the form from a shared text, replacing what it held. */
    fun receiveSharedText(text: String, subject: String?) {
        changeTitle(subject.orEmpty())
        changeAddress(findFirstAddress(text).orEmpty())
    }

    /** Returns whether the bookmark was saved. */
    fun save(): Boolean {
        val draft = validateBookmark(title, address)
        if (draft != null) {
            bookmarks = listOf(store.add(draft)) + bookmarks
            changeTitle("")
            changeAddress("")
        }
        isInvalid = draft == null
        savedState[INVALID] = isInvalid
        return draft != null
    }

    fun delete(bookmark: Bookmark) {
        store.delete(bookmark.id)
        bookmarks = bookmarks.filter { it.id != bookmark.id }
    }

    override fun onCleared() = store.close()

    private companion object {
        const val TITLE = "title"
        const val ADDRESS = "address"
        const val INVALID = "invalid"
    }
}
