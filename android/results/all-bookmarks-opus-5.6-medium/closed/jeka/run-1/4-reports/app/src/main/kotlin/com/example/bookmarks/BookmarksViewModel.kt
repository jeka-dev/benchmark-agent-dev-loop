package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.saveable

class BookmarksViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val store = BookmarkStore(application)

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }

    var search by savedState.saveable { mutableStateOf("") }

    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    private var bookmarks by mutableStateOf(Bookmarks(store.load()))

    val shownBookmarks by derivedStateOf { bookmarks.kept.shown(search) }

    /** Those that [undo] can bring back. */
    val deleted: List<Long> get() = bookmarks.deleted

    fun fill(draft: Draft) {
        title = draft.title
        address = draft.address
    }

    /** Returns the added or updated bookmark, or `null` if it is not valid. */
    fun save(): Bookmark? {
        val updated = bookmarks.save(Draft(title, address))
        invalid = updated == null
        if (updated == null) return null
        update(updated)
        fill(Draft("", ""))
        return updated.kept.first()
    }

    fun delete(bookmark: Bookmark) = update(bookmarks.delete(bookmark.id))

    /** Brings back the last deleted bookmark, and returns its id. */
    fun undo(): Long? {
        val id = deleted.lastOrNull() ?: return null
        update(bookmarks.undoLastDeletion())
        return id
    }

    fun forgetDeleted() {
        bookmarks = bookmarks.forgetDeleted()
    }

    fun toggleFavorite(bookmark: Bookmark) = update(bookmarks.toggleFavorite(bookmark.id))

    private fun update(updated: Bookmarks) {
        store.save(updated.kept)
        bookmarks = updated
    }
}
