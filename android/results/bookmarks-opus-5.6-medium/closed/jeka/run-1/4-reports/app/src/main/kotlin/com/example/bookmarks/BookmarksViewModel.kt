package com.example.bookmarks

import android.app.Application
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val app = application as BookmarksApplication

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }
    var search by savedState.saveable { mutableStateOf("") }

    /** True from a refused bookmark to the next saved one. */
    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    /** Number of times another application filled the fields, for the screen to show the fields again at each one. */
    var receivedCount by mutableIntStateOf(0)
        private set

    /** The deletions that can be undone, the last one at the end. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    private var forgetDeletions: Job? = null

    val bookmarks: StateFlow<List<Bookmark>> =
        app.bookmarkDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save() {
        val valid = validateBookmark(title, address)
        isInvalid = valid == null
        if (valid != null) {
            title = ""
            address = ""
            deletions = deletions.withSaved(valid.address)
            app.write { save(valid) }
        }
    }

    fun delete(bookmark: Bookmark) {
        changeDeletions(deletions.withDeleted(bookmark))
        app.write { delete(bookmark.id) }
    }

    /** Undoes the last deletion. The previous ones, if any, can then be undone too. */
    fun undoDelete() {
        val last = deletions.lastOrNull() ?: return
        changeDeletions(deletions.dropLast(1))
        app.write { restore(last) }
    }

    /** Each change gives the full time again, so that every deletion can be undone at least that long. */
    private fun changeDeletions(changed: List<Deletion>) {
        deletions = changed
        forgetDeletions?.cancel()
        forgetDeletions = viewModelScope.launch {
            delay(undoMillis())
            deletions = emptyList()
        }
    }

    /** Longer when the user asked for it in the accessibility settings. */
    private fun undoMillis(): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return UNDO_MILLIS.toLong()
        val flags = AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS
        return app.getSystemService(AccessibilityManager::class.java)
            .getRecommendedTimeoutMillis(UNDO_MILLIS, flags).toLong()
    }

    fun toggleFavorite(bookmark: Bookmark) {
        app.write { setFavorite(bookmark.id, !bookmark.favorite) }
    }

    /** Fills the fields on behalf of another application. Nothing is saved. */
    fun receive(receivedTitle: String, receivedAddress: String) {
        title = receivedTitle
        address = receivedAddress
        receivedCount++
    }
}

private const val UNDO_MILLIS = 10_000
