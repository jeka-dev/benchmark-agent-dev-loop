package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable

/** State of the screen. What is being entered survives a rotation, and the end of the process in background. */
@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val store = BookmarkStore(application)

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }
    var search by savedState.saveable { mutableStateOf("") }

    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    private var bookmarks by mutableStateOf(store.all())

    /** The bookmarks that match the search, in the order of the list. */
    val shownBookmarks by derivedStateOf { bookmarksToShow(bookmarks, search) }

    /** Returns the id of the saved bookmark, or null when it is not valid, thus not saved. */
    fun save(): Long? {
        val input = checkBookmark(title, address)
        invalid = input == null
        if (input == null) return null
        val id = store.save(input)
        bookmarks = store.all()
        title = ""
        address = ""
        return id
    }

    fun toggleFavorite(bookmark: Bookmark) {
        store.setFavorite(bookmark.id, !bookmark.favorite)
        bookmarks = store.all()
    }

    fun delete(bookmark: Bookmark) {
        store.delete(bookmark.id)
        bookmarks = store.all()
    }

    /** Replaces what is being entered. */
    fun fill(title: String?, address: String?) {
        this.title = title.orEmpty()
        this.address = address.orEmpty()
    }

    override fun onCleared() = store.close()
}
