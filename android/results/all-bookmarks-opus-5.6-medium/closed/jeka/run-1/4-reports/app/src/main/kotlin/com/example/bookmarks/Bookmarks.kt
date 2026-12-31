package com.example.bookmarks

/**
 * The bookmarks, the newest first. Those just deleted keep their place among the others, so that they can come back to
 * it, until they are forgotten.
 *
 * @param deleted the ids of the deleted ones, the last deleted at the end
 */
data class Bookmarks(private val all: List<Bookmark>, val deleted: List<Long> = emptyList()) {

    /** Without the deleted ones. */
    val kept: List<Bookmark> = all.filter { it.id !in deleted }

    /** Returns `null` if the draft is not valid. A deleted bookmark with the same address can't come back any more. */
    fun save(draft: Draft): Bookmarks? {
        val remaining = all.filterNot { it.id in deleted && isSameAddress(it.address, draft.address.trim()) }
        val saved = remaining.withDraft(draft) ?: return null
        return Bookmarks(saved, deleted.filter { id -> saved.any { it.id == id } })
    }

    fun toggleFavorite(id: Long) = copy(all = all.withFavoriteToggled(id))

    fun delete(id: Long) = copy(deleted = deleted - id + id)

    fun undoLastDeletion() = copy(deleted = deleted.dropLast(1))

    fun forgetDeleted() = Bookmarks(kept)
}
