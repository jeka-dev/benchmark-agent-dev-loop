package com.example.bookmarks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(
    savedState: SavedStateHandle,
    private val dao: BookmarkDao,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }

    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    var search by savedState.saveable { mutableStateOf("") }

    /** All of them, or `null` until they are read. */
    val bookmarks: StateFlow<List<Bookmark>?> = dao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun propose(draft: BookmarkDraft) {
        title = draft.title
        address = draft.address
    }

    /** Returns `false` if the bookmark is not valid. */
    fun save(): Boolean {
        val draft = BookmarkDraft(title, address).normalizedOrNull()
        isInvalid = draft == null
        if (draft == null) return false
        writeScope.launch { dao.insert(Bookmark(title = draft.title, address = draft.address)) }
        title = ""
        address = ""
        return true
    }

    fun toggleFavorite(bookmark: Bookmark) {
        writeScope.launch { dao.setFavorite(bookmark.id, !bookmark.favorite) }
    }

    fun delete(bookmark: Bookmark) {
        writeScope.launch { dao.delete(bookmark.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as BookmarksApplication
                BookmarksViewModel(
                    createSavedStateHandle(),
                    application.database.bookmarkDao(),
                    application.writeScope,
                )
            }
        }
    }
}
