package com.example.bookmarks

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.saveable
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class BookmarksViewModel(private val repository: BookmarkRepository, savedState: SavedStateHandle) : ViewModel() {

    var title by savedState.saveable { mutableStateOf("") }

    var address by savedState.saveable { mutableStateOf("") }

    var search by savedState.saveable { mutableStateOf("") }

    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    val listState = LazyListState()

    val bookmarks: StateFlow<List<Bookmark>> =
        repository.newestFirst.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns `true` if the bookmark is valid, thus saved. */
    fun save(): Boolean {
        val bookmark = validBookmark(title, address)
        isInvalid = bookmark == null
        if (bookmark == null) return false
        repository.add(bookmark.title, bookmark.address)
        fill(Draft(title = "", address = ""))
        return true
    }

    fun toggleFavorite(bookmark: Bookmark) = repository.setFavorite(bookmark, !bookmark.favorite)

    fun delete(bookmark: Bookmark) = repository.delete(bookmark)

    fun receive(shared: Draft) {
        fill(shared)
        // The fields are at the top of the list
        listState.requestScrollToItem(0)
    }

    private fun fill(draft: Draft) {
        title = draft.title
        address = draft.address
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY]) as BookmarksApplication
                BookmarksViewModel(application.repository, createSavedStateHandle())
            }
        }
    }
}
