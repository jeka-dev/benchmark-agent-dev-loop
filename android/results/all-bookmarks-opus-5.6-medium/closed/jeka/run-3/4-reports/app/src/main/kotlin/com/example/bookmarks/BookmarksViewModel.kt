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

    private var bookmarks by mutableStateOf(UndoableBookmarks(store.load()))

    val shownBookmarks by derivedStateOf { bookmarks.kept.shownFor(search) }

    /** Not empty while a deletion can be undone. */
    val deletions get() = bookmarks.deletions

    /** The fields have just been filled from outside: the screen has to show them, then sets it back. */
    var showForm by mutableStateOf(false)

    fun fill(draft: Draft) {
        showForm = true
        title = draft.title
        address = draft.address
    }

    /** Returns `true` if the bookmark is saved. */
    fun save(): Boolean {
        val updated = bookmarks.plus(title, address)
        invalid = updated == null
        if (updated == null) return false
        update(updated)
        title = ""
        address = ""
        return true
    }

    fun delete(bookmark: Bookmark) = update(bookmarks.delete(bookmark.id))

    fun undoDeletion() = update(bookmarks.undo())

    fun forgetDeletions() = update(bookmarks.forgetDeletions())

    fun toggleFavorite(bookmark: Bookmark) = update(bookmarks.toggleFavorite(bookmark.id))

    private fun update(updated: UndoableBookmarks) {
        if (updated.kept != bookmarks.kept) store.save(updated.kept)
        bookmarks = updated
    }
}
