package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** What is typed is also kept in [savedState], to survive when the system kills the application in background. */
class BookmarksViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val app = application as BookmarksApplication

    val bookmarks: StateFlow<List<Bookmark>> =
        app.database.bookmarks().newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var title by mutableStateOf(savedState[TITLE] ?: "")
        private set

    var address by mutableStateOf(savedState[ADDRESS] ?: "")
        private set

    var search by mutableStateOf(savedState[SEARCH] ?: "")
        private set

    var invalid by mutableStateOf(savedState[INVALID] ?: false)
        private set

    /** The deletions that can still be undone, the last one at the end. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    fun changeTitle(value: String) {
        title = value
        savedState[TITLE] = value
    }

    fun changeAddress(value: String) {
        address = value
        savedState[ADDRESS] = value
    }

    fun changeSearch(value: String) {
        search = value
        savedState[SEARCH] = value
    }

    fun receiveText(subject: String?, text: String?) {
        fill(subject.orEmpty().trim(), firstAddressIn(text.orEmpty()).orEmpty())
    }

    fun fill(title: String, address: String) {
        changeTitle(title)
        changeAddress(address)
    }

    fun save() {
        val bookmark = bookmarkOf(title, address)
        changeInvalid(bookmark == null)
        if (bookmark != null) {
            app.write { save(bookmark) }
            changeTitle("")
            changeAddress("")
        }
    }

    fun toggleFavorite(bookmark: Bookmark) {
        app.write { setFavorite(bookmark.id, !bookmark.favorite) }
    }

    fun delete(bookmark: Bookmark) {
        if (deletions.any { it.bookmark.id == bookmark.id }) return // Pressed twice
        deletions += Deletion(bookmark, newestId = bookmarks.value.maxOfOrNull { it.id } ?: bookmark.id)
        app.write { delete(bookmark.id) }
    }

    fun undoLastDeletion() {
        val deletion = deletions.lastOrNull() ?: return
        deletions = deletions.dropLast(1)
        app.write { undo(deletion) }
    }

    fun forgetDeletions() {
        deletions = emptyList()
    }

    private fun changeInvalid(value: Boolean) {
        invalid = value
        savedState[INVALID] = value
    }

    private companion object {
        const val TITLE = "title"
        const val ADDRESS = "address"
        const val SEARCH = "search"
        const val INVALID = "invalid"
    }
}
