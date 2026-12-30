package com.example.bookmarks

/**
 * A deletion that can still be undone.
 *
 * @property savedAgain true when the same address was saved since: undoing then replaces that newer bookmark, for the
 * address to be in the list once.
 */
data class Deletion(val bookmark: Bookmark, val savedAgain: Boolean = false)

/** Adds a deletion, the last to be undone first. A second press on the button of the same bookmark adds nothing. */
fun List<Deletion>.withDeleted(bookmark: Bookmark): List<Deletion> =
    if (any { it.bookmark.id == bookmark.id }) this else this + Deletion(bookmark)

fun List<Deletion>.withSaved(address: String): List<Deletion> =
    map { if (isSameAddress(it.bookmark.address, address)) it.copy(savedAgain = true) else it }
