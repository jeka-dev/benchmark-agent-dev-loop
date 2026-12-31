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

    /** All of them, the newest first. */
    private var bookmarks by mutableStateOf(store.load())

    val shownBookmarks by derivedStateOf { bookmarks.shown(search) }

    fun fill(draft: Draft) {
        title = draft.title
        address = draft.address
    }

    /** Returns the added or updated bookmark, or `null` if it is not valid. */
    fun save(): Bookmark? {
        val updated = bookmarks.withDraft(Draft(title, address))
        invalid = updated == null
        if (updated == null) return null
        update(updated)
        fill(Draft("", ""))
        return updated.first()
    }

    fun delete(bookmark: Bookmark) = update(bookmarks.filter { it.id != bookmark.id })

    fun toggleFavorite(bookmark: Bookmark) = update(bookmarks.withFavoriteToggled(bookmark.id))

    private fun update(updated: List<Bookmark>) {
        store.save(updated)
        bookmarks = updated
    }
}
