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

@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(application: Application, state: SavedStateHandle) : AndroidViewModel(application) {

    private val app = application as BookmarksApplication

    var title by state.saveable { mutableStateOf("") }
    var address by state.saveable { mutableStateOf("") }
    var search by state.saveable { mutableStateOf("") }
    var isInvalid by state.saveable { mutableStateOf(false) }
        private set

    /** All the bookmarks, or null until they are loaded. */
    val bookmarks: StateFlow<List<Bookmark>?> = app.bookmarks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns false, and keeps the fields, if the bookmark is not valid. */
    fun save(): Boolean {
        val bookmark = bookmarkOf(title, address)
        isInvalid = bookmark == null
        if (bookmark == null) return false
        app.save(bookmark)
        title = ""
        address = ""
        return true
    }

    fun toggleFavorite(bookmark: Bookmark) = app.setFavorite(bookmark, !bookmark.isFavorite)

    fun delete(bookmark: Bookmark) = app.delete(bookmark)

    fun fill(title: String?, address: String?) {
        this.title = title.orEmpty()
        this.address = address.orEmpty()
    }
}
