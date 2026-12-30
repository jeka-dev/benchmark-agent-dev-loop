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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val UNDO_MILLIS = 10_000L

class BookmarksViewModel(private val repository: BookmarkRepository, savedState: SavedStateHandle) : ViewModel() {

    var title by savedState.saveable { mutableStateOf("") }

    var address by savedState.saveable { mutableStateOf("") }

    var search by savedState.saveable { mutableStateOf("") }

    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    /** The deletions that can be undone, the last one first to be undone. */
    private var deletions by mutableStateOf(emptyList<Deletion>())

    private var endOfUndo: Job? = null

    val canUndo get() = deletions.isNotEmpty()

    val listState = LazyListState()

    val bookmarks: StateFlow<List<Bookmark>> =
        repository.newestFirst.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns `true` if the bookmark is valid, thus saved. */
    fun save(): Boolean {
        val bookmark = validBookmark(title, address)
        isInvalid = bookmark == null
        if (bookmark == null) return false
        repository.save(bookmark)
        fill(Draft(title = "", address = ""))
        return true
    }

    fun toggleFavorite(bookmark: Bookmark) = repository.setFavorite(bookmark, !bookmark.favorite)

    fun delete(bookmark: Bookmark) {
        // A second tap, before the bookmark leaves the screen
        if (deletions.any { it.bookmark.id == bookmark.id }) return
        repository.delete(bookmark)
        updateDeletions(deletions + Deletion(bookmark, newestId = bookmarks.value.maxOfOrNull { it.id } ?: bookmark.id))
    }

    fun undo() {
        val deletion = deletions.lastOrNull() ?: return
        repository.restore(deletion)
        updateDeletions(deletions - deletion)
    }

    private fun updateDeletions(value: List<Deletion>) {
        deletions = value
        endOfUndo?.cancel()
        endOfUndo = viewModelScope.launch {
            delay(UNDO_MILLIS)
            deletions = emptyList()
        }
    }

    fun receive(draft: Draft) {
        fill(draft)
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
