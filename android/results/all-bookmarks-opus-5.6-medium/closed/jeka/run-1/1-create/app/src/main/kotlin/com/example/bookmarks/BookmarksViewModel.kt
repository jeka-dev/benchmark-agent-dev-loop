package com.example.bookmarks

import android.app.Application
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

    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    var bookmarks by mutableStateOf(store.load())
        private set

    fun fill(draft: Draft) {
        title = draft.title
        address = draft.address
    }

    /** Returns whether the bookmark was added. */
    fun save(): Boolean {
        val updated = bookmarks.withDraft(Draft(title, address))
        invalid = updated == null
        if (updated == null) return false
        update(updated)
        fill(Draft("", ""))
        return true
    }

    fun delete(bookmark: Bookmark) = update(bookmarks.filter { it.id != bookmark.id })

    private fun update(updated: List<Bookmark>) {
        store.save(updated)
        bookmarks = updated
    }
}
