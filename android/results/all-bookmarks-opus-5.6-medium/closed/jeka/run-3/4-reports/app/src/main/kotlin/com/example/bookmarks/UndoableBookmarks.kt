package com.example.bookmarks

/**
 * The bookmarks, and the last deletions as long as they can be undone.
 * A deleted bookmark keeps its place in [all], so that it comes back there whatever has changed around it.
 */
data class UndoableBookmarks(
    private val all: List<Bookmark>,
    /** The ids of the deleted bookmarks, the last deleted at the end. */
    val deletions: List<Long> = emptyList(),
) {
    /** The bookmarks without the deleted ones: what is shown, and saved on the device. */
    val kept: List<Bookmark> = all.filterNot { it.id in deletions }

    fun delete(id: Long) = copy(deletions = deletions + id)

    /** Brings back the last deleted bookmark. */
    fun undo() = copy(deletions = deletions.dropLast(1))

    fun forgetDeletions() = UndoableBookmarks(kept)

    fun toggleFavorite(id: Long) = copy(all = all.toggleFavorite(id))

    /** See [plusBookmark]. A deleted bookmark with this address can't come back anymore: an address is there once. */
    fun plus(title: String, address: String): UndoableBookmarks? {
        if (!isValidAddress(address.trim())) return null
        val candidates = all.filterNot { it.id in deletions && isSameAddress(it.address, address.trim()) }
        return UndoableBookmarks(
            all = candidates.plusBookmark(title, address) ?: return null,
            deletions = deletions.filter { id -> candidates.any { it.id == id } },
        )
    }
}
