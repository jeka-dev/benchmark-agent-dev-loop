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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val dao = BookmarkDatabase.get(application).bookmarks()

    var title by savedState.saveable { mutableStateOf("") }

    var address by savedState.saveable { mutableStateOf("") }

    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    var search by savedState.saveable { mutableStateOf("") }

    /** The bookmark to bring into view, until the screen has done it. */
    var justSavedId by mutableStateOf<Long?>(null)
        private set

    /** The bookmarks whose deletion can be undone, the last deleted at the end. */
    var deleted by mutableStateOf(emptyList<DeletedBookmark>())
        private set

    val bookmarks: StateFlow<List<Bookmark>> =
        dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Fills the fields with the text another application shares. */
    fun receiveText(subject: String?, text: String?) {
        title = subject.orEmpty().trim()
        address = firstAddress(text.orEmpty()).orEmpty()
    }

    /** Fills the fields with the parameters of a link `bookmarks://add`. */
    fun receiveLink(title: String?, url: String?) {
        this.title = title.orEmpty()
        address = url.orEmpty()
    }

    fun save() {
        val bookmark = validate(title, address)
        invalid = bookmark == null
        if (bookmark == null) return
        title = ""
        address = ""
        viewModelScope.launch { justSavedId = dao.save(bookmark) }
    }

    fun justSavedIsShown() {
        justSavedId = null
    }

    fun toggleFavorite(bookmark: Bookmark) {
        viewModelScope.launch { dao.setFavorite(bookmark.id, !bookmark.favorite) }
    }

    fun delete(bookmark: Bookmark) {
        viewModelScope.launch {
            dao.deleteWithUndo(bookmark.id)?.let { deleted += it }
        }
    }

    /** Brings back the last deleted bookmark. The deletions before it can still be undone. */
    fun undoDelete() {
        val last = deleted.lastOrNull() ?: return
        deleted = deleted.dropLast(1)
        viewModelScope.launch { dao.undoDelete(last) }
    }

    fun forgetDeleted() {
        deleted = emptyList()
    }
}
