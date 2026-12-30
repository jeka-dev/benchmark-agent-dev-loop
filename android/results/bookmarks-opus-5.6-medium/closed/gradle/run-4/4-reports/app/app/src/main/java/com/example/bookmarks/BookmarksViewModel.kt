package com.example.bookmarks

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle

/** State of the screen. The form survives rotation, and the system killing the process. */
class BookmarksViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val store = BookmarkStore(application)

    private var bookmarks by mutableStateOf(store.all())

    var search by mutableStateOf(savedState[SEARCH] ?: "")
        private set

    /** The bookmarks of the list, in order. */
    val shownBookmarks by derivedStateOf { bookmarksToShow(bookmarks, search) }

    var title by mutableStateOf(savedState[TITLE] ?: "")
        private set

    var address by mutableStateOf(savedState[ADDRESS] ?: "")
        private set

    var isInvalid by mutableStateOf(savedState[INVALID] ?: false)
        private set

    /** The deletions that can still be undone, the latest at the end. */
    var deletions by mutableStateOf(emptyList<Deletion>())
        private set

    fun changeTitle(value: String) {
        title = value
        savedState[TITLE] = value
    }

    fun changeAddress(value: String) {
        address = value
        savedState[ADDRESS] = value
    }

    fun changeSearch(value: String) {
        search = value
        savedState[SEARCH] = value
    }

    /** Fills the form with what another application sent, replacing what it held. */
    fun fillForm(title: String?, address: String?) {
        changeTitle(title.orEmpty())
        changeAddress(address.orEmpty())
    }

    /** Returns the saved bookmark, or null when the form is not valid. */
    fun save(): Bookmark? {
        val draft = validateBookmark(title, address)
        val saved = draft?.let(::store)
        if (saved != null) {
            changeTitle("")
            changeAddress("")
        }
        isInvalid = saved == null
        savedState[INVALID] = isInvalid
        return saved
    }

    private fun store(draft: BookmarkDraft): Bookmark {
        val replaced = bookmarks.filter { isSameAddress(it.address, draft.address) }
        val saved = store.add(replaceSaved(replaced, draft), replaced)
        bookmarks = bookmarks - replaced.toSet() + saved
        return saved
    }

    fun toggleFavorite(bookmark: Bookmark) {
        val toggled = bookmark.copy(isFavorite = !bookmark.isFavorite)
        store.setFavorite(toggled.id, toggled.isFavorite)
        bookmarks = bookmarks.map { if (it.id == toggled.id) toggled else it }
    }

    fun delete(bookmark: Bookmark) {
        val deletion = Deletion(bookmark, newestId = bookmarks.maxOf(Bookmark::id))
        store.delete(bookmark.id)
        bookmarks = bookmarks.filter { it.id != bookmark.id }
        deletions = deletions + deletion
    }

    /** Brings back the bookmark deleted last, and returns it. Its id, hence its place, is unchanged. */
    fun undoDeletion(): Bookmark? {
        val deletion = deletions.lastOrNull() ?: return null
        val replaced = replacedByUndo(bookmarks, deletion)
        store.restore(deletion.bookmark, replaced)
        bookmarks = bookmarks - replaced.toSet() + deletion.bookmark
        deletions = deletions.dropLast(1)
        return deletion.bookmark
    }

    fun forgetDeletions() {
        deletions = emptyList()
    }

    override fun onCleared() = store.close()

    private companion object {
        const val TITLE = "title"
        const val ADDRESS = "address"
        const val SEARCH = "search"
        const val INVALID = "invalid"
    }
}
