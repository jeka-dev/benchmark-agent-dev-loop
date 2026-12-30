package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable

/** The state of the screen. What is being typed also survives the death of the process. */
@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(
    application: Application,
    savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val store = BookmarkStore(application)

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }

    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    var search by savedState.saveable { mutableStateOf("") }

    private var bookmarks by mutableStateOf(store.all())

    val shownBookmarks by derivedStateOf { shownBookmarks(bookmarks, search) }

    /** The deletions that can still be undone, the last one at the end. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    /** Counts the times another application filled the fields, so that the screen can bring the fields into view. */
    var filledCount by mutableIntStateOf(0)
        private set

    fun save() {
        val draft = bookmarkDraftOf(title, address)
        isInvalid = draft == null
        if (draft == null) return
        store.save(draft)
        bookmarks = store.all()
        title = ""
        address = ""
    }

    fun toggleFavorite(bookmark: Bookmark) {
        store.setFavorite(bookmark.id, !bookmark.isFavorite)
        bookmarks = store.all()
    }

    fun delete(bookmark: Bookmark) {
        val deletion = Deletion(bookmark, newestId = bookmarks.maxOf(Bookmark::id))
        store.delete(bookmark.id)
        bookmarks = store.all()
        deletions += deletion
    }

    /** Undoes the last deletion. The previous ones can then be undone in turn. */
    fun undoDeletion() {
        val deletion = deletions.lastOrNull() ?: return
        store.undo(deletion)
        bookmarks = store.all()
        deletions -= deletion
    }

    fun forgetDeletions() {
        deletions = emptyList()
    }

    /** Fills the fields with what comes from another application. */
    fun fill(title: String, address: String) {
        this.title = title
        this.address = address
        filledCount++
    }

    override fun onCleared() = store.close()
}
