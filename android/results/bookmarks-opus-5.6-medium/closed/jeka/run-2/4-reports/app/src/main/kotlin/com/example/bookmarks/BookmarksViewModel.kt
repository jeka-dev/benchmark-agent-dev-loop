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
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

private val UNDO_DURATION = 10.seconds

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

    // Here rather than in the screen, for a rotation not to take the undo away.
    private var deletions by mutableStateOf(emptyList<Deletion>())
    private var undoExpiration: Job? = null

    val canUndo by derivedStateOf { deletions.isNotEmpty() }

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
        deletions = deletions + Deletion(bookmark, lastId = bookmarks.maxOf { it.id })
        store.delete(bookmark.id)
        bookmarks = store.all()
        restartUndoExpiration()
    }

    /** Brings back the last deleted bookmark, then the one before if pressed again. Returns its id. */
    fun undoDelete(): Long? {
        val deletion = deletions.lastOrNull() ?: return null
        deletions = deletions.dropLast(1)
        store.restore(deletion)
        bookmarks = store.all()
        restartUndoExpiration()
        return deletion.bookmark.id
    }

    private fun restartUndoExpiration() {
        undoExpiration?.cancel()
        undoExpiration = viewModelScope.launch {
            delay(UNDO_DURATION)
            deletions = emptyList()
        }
    }

    /** Replaces what is being entered. */
    fun fill(title: String?, address: String?) {
        this.title = title.orEmpty()
        this.address = address.orEmpty()
    }

    override fun onCleared() = store.close()
}
