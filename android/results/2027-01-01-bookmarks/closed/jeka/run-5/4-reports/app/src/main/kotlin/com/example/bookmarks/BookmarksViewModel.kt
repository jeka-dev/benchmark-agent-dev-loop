package com.example.bookmarks

import android.app.Application
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The fields are in the saved state: they survive a rotation, and the end of the process in background. */
@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val dao = BookmarkDatabase.get(application).bookmarks()

    val bookmarks: StateFlow<List<Bookmark>> =
        dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var title by savedState.saveable { mutableStateOf("") }

    var address by savedState.saveable { mutableStateOf("") }

    var search by savedState.saveable { mutableStateOf("") }

    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    /** What can be brought back, the last deleted at the end: a second deletion does not prevent to undo the first. */
    private var deleted by mutableStateOf(emptyList<DeletedBookmark>())

    val canUndo: Boolean get() = deleted.isNotEmpty()

    private var undoTimeout: Job? = null

    fun save() {
        val draft = validate(title, address)
        invalid = draft == null
        if (draft != null) {
            title = ""
            address = ""
            write { dao.save(draft) }
        }
    }

    fun toggleFavorite(bookmark: Bookmark) = write { dao.setFavorite(bookmark.id, !bookmark.favorite) }

    fun delete(bookmark: Bookmark) = write {
        dao.deleteForUndo(bookmark.id)?.let {
            deleted += it
            restartUndoTimeout()
        }
    }

    /** Brings back the last deleted bookmark. */
    fun undo() {
        val last = deleted.lastOrNull() ?: return
        deleted = deleted.dropLast(1)
        restartUndoTimeout()
        write { dao.restore(last) }
    }

    private fun restartUndoTimeout() {
        undoTimeout?.cancel()
        undoTimeout = viewModelScope.launch {
            delay(undoMillis())
            deleted = emptyList()
        }
    }

    /** Longer for the users who asked Android for more time to act. */
    private fun undoMillis(): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return UNDO_MILLIS.toLong()
        return getApplication<Application>().getSystemService(AccessibilityManager::class.java)
            .getRecommendedTimeoutMillis(
                UNDO_MILLIS, AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS,
            ).toLong()
    }

    fun receive(draft: Draft) {
        title = draft.title
        address = draft.address
    }

    /** Leaving the screen does not cancel a write. */
    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { action() } }
    }

    private companion object {
        const val UNDO_MILLIS = 10_000
    }
}
