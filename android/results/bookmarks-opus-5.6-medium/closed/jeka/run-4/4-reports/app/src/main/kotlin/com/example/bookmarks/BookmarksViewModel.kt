package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The screen must propose to undo a deletion for at least 5 seconds. */
private const val UNDO_MILLIS = 10_000L

@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(application: Application, state: SavedStateHandle) : AndroidViewModel(application) {

    private val app = application as BookmarksApplication

    var title by state.saveable { mutableStateOf("") }
    var address by state.saveable { mutableStateOf("") }
    var search by state.saveable { mutableStateOf("") }
    var isInvalid by state.saveable { mutableStateOf(false) }
        private set

    /** The deletions that can still be undone, the last one at the end. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    /** All the bookmarks, or null until they are loaded. */
    val bookmarks: StateFlow<List<Bookmark>?> = app.bookmarks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns false, and keeps the fields, if the bookmark is not valid. */
    fun save(): Boolean {
        val bookmark = bookmarkOf(title, address)
        isInvalid = bookmark == null
        if (bookmark == null) return false
        app.save(bookmark)
        title = ""
        address = ""
        return true
    }

    fun toggleFavorite(bookmark: Bookmark) = app.setFavorite(bookmark, !bookmark.isFavorite)

    fun delete(bookmark: Bookmark) {
        // The button may be pressed twice before the bookmark leaves the screen
        if (deletions.any { it.bookmark.id == bookmark.id }) return
        val deletion = Deletion(bookmark, newestId = bookmarks.value.orEmpty().maxOfOrNull { it.id } ?: bookmark.id)
        app.delete(bookmark)
        deletions += deletion
        viewModelScope.launch {
            delay(UNDO_MILLIS)
            // By identity: the same bookmark may have been brought back, then deleted again
            deletions = deletions.filter { it !== deletion }
        }
    }

    /** Brings back the last deleted bookmark. The former deletions can still be undone after it. */
    fun undoDeletion() {
        val deletion = deletions.lastOrNull() ?: return
        deletions = deletions - deletion
        app.restore(deletion)
    }

    fun fill(title: String?, address: String?) {
        this.title = title.orEmpty()
        this.address = address.orEmpty()
    }
}
