package com.example.bookmarks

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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookmarksViewModel(
    private val dao: BookmarkDao,
    savedState: SavedStateHandle,
) : ViewModel() {

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }
    var search by savedState.saveable { mutableStateOf("") }
    var invalid by savedState.saveable { mutableStateOf(false) }
        private set

    var deletions by mutableStateOf(Deletions())
        private set

    val bookmarks: StateFlow<List<Bookmark>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun fill(draft: Draft) {
        title = draft.title
        address = draft.address
    }

    fun save() {
        val bookmark = bookmarkOf(title, address)
        invalid = bookmark == null
        if (bookmark != null) {
            fill(Draft(title = "", address = ""))
            deletions = deletions.afterSaving(bookmark)
            write { dao.save(bookmark) }
        }
    }

    fun delete(bookmark: Bookmark) = write {
        dao.remove(bookmark.id)?.let { deletions += it }
    }

    fun undoLastDeletion() {
        val bookmark = deletions.last ?: return
        deletions = deletions.withoutLast()
        write { dao.insert(bookmark) }
    }

    fun forgetDeletions() {
        deletions = Deletions()
    }

    fun toggleFavorite(bookmark: Bookmark) =
        write { dao.setFavorite(bookmark.id, !bookmark.favorite) }

    /** Completes even when the screen is closed in the meantime. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as BookmarksApplication
                BookmarksViewModel(application.database.bookmarks(), createSavedStateHandle())
            }
        }
    }
}
