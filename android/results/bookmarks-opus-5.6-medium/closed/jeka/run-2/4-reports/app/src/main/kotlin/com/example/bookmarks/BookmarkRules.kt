package com.example.bookmarks

private val ADDRESS_SCHEMES = listOf("http://", "https://")

// \p{Z} adds the Unicode spaces, such as the non-breaking one, that \s misses on the JVM.
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

// The scheme, the user if any, the host with its port, and the rest.
private val ADDRESS_PARTS = Regex("""(https?://)([^/?#]*@)?([^/?#]*)(.*)""", RegexOption.IGNORE_CASE)

private const val SENTENCE_PUNCTUATION = ".,;:!?'’”»…"

/** What the user has entered, once checked and cleaned. */
data class BookmarkInput(val title: String, val address: String)

/** Returns the bookmark to save, without its surrounding spaces, or null when it is not valid. */
fun checkBookmark(title: String, address: String): BookmarkInput? {
    val input = BookmarkInput(title.trim(), address.trim())
    return input.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean =
    ADDRESS_SCHEMES.any { address.startsWith(it, ignoreCase = true) && address.length > it.length } &&
        address.none { it.isWhitespace() }

/** Returns the first web address of a text, without the punctuation of the sentence around it, or null. */
fun findAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty() && (result.last() in SENTENCE_PUNCTUATION || endsWithUnopenedBracket(result))) {
        result = result.dropLast(1)
    }
    return result
}

/** The final bracket belongs to `https://host/a_(b)`, but not to `(see https://host/a)`. */
private fun endsWithUnopenedBracket(address: String): Boolean {
    val closing = address.last()
    val opening = when (closing) {
        ')' -> '('
        ']' -> '['
        '}' -> '{'
        else -> return false
    }
    return address.count { it == closing } > address.count { it == opening }
}

/** Returns the bookmarks to show for this search: the favorites first, and the newest first in both groups. */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { search.isBlank() || it.title.contains(search, true) || it.address.contains(search, true) }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

/** Whether the addresses only differ by the case of `http` and of the host, or by a `/` at the end. */
fun isSameAddress(address: String, other: String): Boolean {
    val a = withLowercaseHost(address)
    val b = withLowercaseHost(other)
    return a == b || "$a/" == b || a == "$b/"
}

private fun withLowercaseHost(address: String): String {
    val (scheme, user, host, rest) = ADDRESS_PARTS.matchEntire(address)?.destructured ?: return address
    return scheme.lowercase() + user + host.lowercase() + rest
}

/** The bookmark to add as the newest one, in place of those it replaces. */
data class BookmarkToSave(
    val title: String,
    val address: String,
    val favorite: Boolean,
    val replacedIds: List<Long>,
)

/**
 * An address is saved once: the new title replaces the one of the bookmark that has this address, which remains a
 * favorite. There can be several to replace, as version 1.1.0 and the former ones accepted the same address many times.
 */
fun bookmarkToSave(input: BookmarkInput, bookmarks: List<Bookmark>): BookmarkToSave {
    val replaced = bookmarks.filter { isSameAddress(it.address, input.address) }
    return BookmarkToSave(
        title = input.title,
        address = replaced.maxByOrNull { it.id }?.address ?: input.address,
        favorite = replaced.any { it.favorite },
        replacedIds = replaced.map { it.id },
    )
}

/** A bookmark that can be brought back, and the greatest id there was when it was deleted. */
data class Deletion(val bookmark: Bookmark, val lastId: Long)

/**
 * Returns the ids of the bookmarks to remove when the deleted one is brought back: its address may have been saved
 * again since then, and an address is saved once. Those that were already beside it stay.
 */
fun idsReplacedByUndo(deletion: Deletion, bookmarks: List<Bookmark>): List<Long> =
    bookmarks
        .filter { it.id > deletion.lastId && isSameAddress(it.address, deletion.bookmark.address) }
        .map { it.id }
