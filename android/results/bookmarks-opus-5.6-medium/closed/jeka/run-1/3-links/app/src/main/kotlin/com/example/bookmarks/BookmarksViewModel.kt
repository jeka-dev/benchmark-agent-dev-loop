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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {

    private val dao = (application as BookmarksApplication).bookmarkDao
    private val writeScope = (application as BookmarksApplication).writeScope

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }
    var search by savedState.saveable { mutableStateOf("") }

    /** True from a refused bookmark to the next saved one. */
    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    /** Number of times another application filled the fields, for the screen to show the fields again at each one. */
    var receivedCount by mutableIntStateOf(0)
        private set

    val bookmarks: StateFlow<List<Bookmark>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save() {
        val valid = validateBookmark(title, address)
        isInvalid = valid == null
        if (valid != null) {
            title = ""
            address = ""
            writeScope.launch { dao.save(valid) }
        }
    }

    fun delete(bookmark: Bookmark) {
        writeScope.launch { dao.delete(bookmark.id) }
    }

    fun toggleFavorite(bookmark: Bookmark) {
        writeScope.launch { dao.setFavorite(bookmark.id, !bookmark.favorite) }
    }

    /** Fills the fields on behalf of another application. Nothing is saved. */
    fun receive(receivedTitle: String, receivedAddress: String) {
        title = receivedTitle
        address = receivedAddress
        receivedCount++
    }
}
