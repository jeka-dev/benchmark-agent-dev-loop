package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The fields and the error survive the death of the process in background, thanks to [SavedStateHandle]. */
@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(application: Application, state: SavedStateHandle) : AndroidViewModel(application) {

    private val dao = BookmarkDatabase.get(application).bookmarks()

    val bookmarks = dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var title by state.saveable { mutableStateOf("") }
    var address by state.saveable { mutableStateOf("") }
    var search by state.saveable { mutableStateOf("") }
    var invalid by state.saveable { mutableStateOf(false) }
        private set

    /** Number of drafts received from other applications: the screen shows the fields when it changes. */
    var receivedCount by mutableIntStateOf(0)
        private set

    /** The deletions that can be undone, the last one at the end. Kept here, they survive a rotation. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    fun receive(draft: Draft) {
        title = draft.title
        address = draft.address
        receivedCount++
    }

    fun save() {
        val valid = Draft(title, address).toValidOrNull()
        invalid = valid == null
        if (valid == null) return
        title = ""
        address = ""
        write { dao.save(valid) }
    }

    fun toggleFavorite(bookmark: Bookmark) = write { dao.setFavorite(bookmark.id, !bookmark.favorite) }

    fun delete(bookmark: Bookmark) = write { dao.remove(bookmark.id)?.let { deletions += it } }

    /** Restores the last deleted bookmark. The ones deleted just before can still be restored after it. */
    fun undoDelete() {
        val last = deletions.lastOrNull() ?: return
        deletions = deletions.dropLast(1)
        write { dao.restore(last) }
    }

    fun forgetDeletions() {
        deletions = emptyList()
    }

    /** Leaving the screen just after a tap must not cancel the writing. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }
}
