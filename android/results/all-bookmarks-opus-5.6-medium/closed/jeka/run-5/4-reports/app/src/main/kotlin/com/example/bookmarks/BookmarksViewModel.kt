package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookmarksViewModel(
    application: Application,
    savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val dao = BookmarkDatabase.get(application).bookmarks()

    var title by savedState.saveable { mutableStateOf("") }

    var address by savedState.saveable { mutableStateOf("") }

    var search by savedState.saveable { mutableStateOf("") }

    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    /** The deletions that can be undone, the last one at the end. */
    var deleted by mutableStateOf(emptyList<Bookmark>())
        private set

    /** Number of texts and links received, for the screen to show the fields again at each one. */
    var receivedCount by mutableIntStateOf(0)
        private set

    val bookmarks: StateFlow<List<Bookmark>> =
        dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun receive(draft: Draft) {
        title = draft.title
        address = draft.address
        receivedCount++
    }

    /** Returns false, and keeps the fields, when the bookmark is not valid. */
    fun save(): Boolean {
        val valid = validBookmark(title, address)
        isInvalid = valid == null
        if (valid == null) return false
        title = ""
        address = ""
        deleted = undoableAfterSaving(valid.address, deleted)
        write { dao.save(valid) }
        return true
    }

    fun delete(bookmark: Bookmark) {
        if (deleted.any { it.id == bookmark.id }) return
        deleted = deleted + bookmark
        write { dao.delete(bookmark.id) }
    }

    /** Brings the last deleted bookmark back. The ones deleted just before can then be brought back too. */
    fun undoDelete() {
        val bookmark = deleted.lastOrNull() ?: return
        deleted = deleted - bookmark
        write { dao.restore(bookmark) }
    }

    fun forgetDeleted() {
        deleted = emptyList()
    }

    fun toggleFavorite(bookmark: Bookmark) = write { dao.setFavorite(bookmark.id, !bookmark.isFavorite) }

    /** The write goes to its end, even when the screen is closed in the meantime. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }
}
