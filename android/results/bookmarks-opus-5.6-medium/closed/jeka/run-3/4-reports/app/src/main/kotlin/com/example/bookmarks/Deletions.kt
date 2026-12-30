package com.example.bookmarks

/** The deletions that can still be undone, the last one first. */
data class Deletions(private val bookmarks: List<Bookmark> = emptyList()) {

    /** The bookmark that comes back with the next undo. */
    val last: Bookmark? get() = bookmarks.lastOrNull()

    operator fun plus(deleted: Bookmark) = Deletions(bookmarks + deleted)

    fun withoutLast() = Deletions(bookmarks.dropLast(1))

    /** An address saved again is not brought back: it would be twice in the list. */
    fun afterSaving(saved: Bookmark) = Deletions(bookmarks - withSameAddress(saved, bookmarks).toSet())
}
