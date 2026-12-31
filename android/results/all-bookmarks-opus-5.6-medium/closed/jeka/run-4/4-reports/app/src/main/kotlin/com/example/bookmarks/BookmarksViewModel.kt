package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel(
    application: Application,
    savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val dao = BookmarkDatabase.get(application).bookmarks()

    val bookmarks: StateFlow<List<Bookmark>> =
        dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Here rather than in the screen, for `Undo` to remain when the phone is turned.
    private val recentDeletions = RecentDeletions(viewModelScope)
    val pendingDeletions = recentDeletions.pending

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }
    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set
    var search by savedState.saveable { mutableStateOf("") }

    fun save() {
        val bookmark = bookmarkOf(title, address)
        isInvalid = bookmark == null
        if (bookmark == null) return
        title = ""
        address = ""
        viewModelScope.launch { dao.save(bookmark) }
    }

    fun toggleFavorite(bookmark: Bookmark) {
        viewModelScope.launch { dao.setFavorite(bookmark.id, !bookmark.favorite) }
    }

    fun delete(bookmark: Bookmark) {
        viewModelScope.launch { dao.take(bookmark.id)?.let(recentDeletions::add) }
    }

    fun undoDelete() {
        val bookmark = recentDeletions.takeLast() ?: return
        viewModelScope.launch { dao.restore(bookmark) }
    }

    /** Fills the fields with what another application sent. */
    fun receive(title: String?, address: String?) {
        this.title = title.orEmpty()
        this.address = address.orEmpty()
    }
}
