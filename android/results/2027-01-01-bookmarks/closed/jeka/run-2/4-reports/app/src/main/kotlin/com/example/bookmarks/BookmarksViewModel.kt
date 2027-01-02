package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.getValue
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

class BookmarksViewModel(application: Application, savedState: SavedStateHandle) :
    AndroidViewModel(application) {

    private val dao = BookmarkDatabase.get(application).bookmarks()

    val bookmarks: StateFlow<List<Bookmark>> = dao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var title by savedState.saveable { mutableStateOf("") }

    var address by savedState.saveable { mutableStateOf("") }

    var search by savedState.saveable { mutableStateOf("") }

    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    /** The deletions that can still be undone, the last one at the end. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    /** Whether the fields were filled by another application, and have to be brought into view. */
    var fieldsToShow by mutableStateOf(false)
        private set

    fun fieldsShown() {
        fieldsToShow = false
    }

    fun propose(draft: BookmarkDraft) {
        title = draft.title
        address = draft.address
        fieldsToShow = true
    }

    fun save() {
        val valid = validBookmark(title, address)
        invalid = valid == null
        if (valid == null) return
        title = ""
        address = ""
        write { dao.save(valid) }
    }

    fun toggleFavorite(bookmark: Bookmark) = write { dao.setFavorite(bookmark.id, !bookmark.favorite) }

    fun delete(bookmark: Bookmark) {
        // A second press, before the list is updated.
        if (deletions.any { it.bookmark.id == bookmark.id }) return
        val newestId = maxOf(bookmark.id, bookmarks.value.maxOfOrNull { it.id } ?: 0)
        deletions += Deletion(bookmark, newestId)
        write { dao.delete(listOf(bookmark)) }
    }

    fun undo(deletion: Deletion) {
        if (deletion !in deletions) return
        deletions -= deletion
        write { dao.undo(deletion) }
    }

    /** The user had the time to undo these deletions. */
    fun forget(expired: List<Deletion>) {
        deletions -= expired
    }

    /** Goes to its end even if the user leaves the screen in the meantime. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }
}
