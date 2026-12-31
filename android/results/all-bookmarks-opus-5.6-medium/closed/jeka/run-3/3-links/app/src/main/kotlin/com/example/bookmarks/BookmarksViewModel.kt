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

/** The fields and the message are in the saved state, to survive when the system stops the process in background. */
@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val store = BookmarkStore(application)

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }
    var search by savedState.saveable { mutableStateOf("") }

    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    private var bookmarks by mutableStateOf(store.load())

    val shownBookmarks by derivedStateOf { bookmarks.shownFor(search) }

    /** The fields have just been filled from outside: the screen has to show them, then sets it back. */
    var showForm by mutableStateOf(false)

    fun fill(draft: Draft) {
        showForm = true
        title = draft.title
        address = draft.address
    }

    /** Returns `true` if the bookmark is saved. */
    fun save(): Boolean {
        val updated = bookmarks.plusBookmark(title, address)
        invalid = updated == null
        if (updated == null) return false
        update(updated)
        title = ""
        address = ""
        return true
    }

    fun delete(bookmark: Bookmark) = update(bookmarks.minusBookmark(bookmark.id))

    fun toggleFavorite(bookmark: Bookmark) = update(bookmarks.toggleFavorite(bookmark.id))

    private fun update(updated: List<Bookmark>) {
        store.save(updated)
        bookmarks = updated
    }
}
