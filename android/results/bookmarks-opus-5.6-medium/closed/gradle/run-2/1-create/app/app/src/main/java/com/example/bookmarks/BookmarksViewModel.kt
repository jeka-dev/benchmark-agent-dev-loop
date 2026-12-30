package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable

/** The state of the screen. What is being typed also survives the death of the process. */
@OptIn(SavedStateHandleSaveableApi::class)
class BookmarksViewModel(
    application: Application,
    savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val store = BookmarkStore(application)

    var title by savedState.saveable { mutableStateOf("") }
    var address by savedState.saveable { mutableStateOf("") }

    var isInvalid by savedState.saveable { mutableStateOf(false) }
        private set

    var bookmarks by mutableStateOf(store.newestFirst())
        private set

    /** Counts the shared texts, so that the screen can bring the fields into view. */
    var sharedCount by mutableIntStateOf(0)
        private set

    fun save() {
        val draft = bookmarkDraftOf(title, address)
        isInvalid = draft == null
        if (draft == null) return
        store.add(draft)
        bookmarks = store.newestFirst()
        title = ""
        address = ""
    }

    fun delete(bookmark: Bookmark) {
        store.delete(bookmark.id)
        bookmarks = store.newestFirst()
    }

    fun receive(text: String, subject: String) {
        title = subject
        address = firstWebAddress(text).orEmpty()
        sharedCount++
    }

    override fun onCleared() = store.close()
}
