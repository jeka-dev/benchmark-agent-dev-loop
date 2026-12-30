package com.example.bookmarks

/** A bookmark that respects the rules, and is not stored yet. */
data class NewBookmark(
    val title: String,
    val address: String,
    val isFavorite: Boolean = false,
)

/** A stored bookmark. The newest one has the greatest [id]. */
data class Bookmark(
    val id: Long,
    val title: String,
    val address: String,
    val isFavorite: Boolean = false,
)

private val SCHEMES = listOf("http://", "https://")

/** Characters that end an address when it is quoted or put between brackets in a text. */
private const val DELIMITERS = "<>\"“”«»"

/** Punctuation that belongs to the sentence, not to the address, when it comes last. */
private const val TRAILING_PUNCTUATION = ".,;:!?'’…。，、；：！？"

fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it, ignoreCase = true) && address.length > it.length } &&
        address.none(Char::isWhitespace)

/** The bookmark to store for what was typed, or null when it is not valid. */
fun newBookmark(title: String, address: String): NewBookmark? {
    val bookmark = NewBookmark(title.trim(), address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/** Whether two valid addresses only differ by the case of the scheme and host, or by a last `/`. */
fun isSameAddress(first: String, second: String): Boolean =
    comparableAddress(first) == comparableAddress(second)

private fun comparableAddress(address: String): String {
    val authorityStart = address.indexOf("://") + 3
    val authorityEnd = address.indexOfAny(charArrayOf('/', '?', '#'), authorityStart)
        .let { if (it == -1) address.length else it }
    // A user name and a password, which come before the host, are case sensitive.
    val hostStart = address.lastIndexOf('@', authorityEnd - 1) + 1
    val scheme = address.substring(0, authorityStart).lowercase()
    val user = address.substring(authorityStart, maxOf(authorityStart, hostStart))
    val host = address.substring(maxOf(authorityStart, hostStart), authorityEnd).lowercase()
    return scheme + user + host + address.substring(authorityEnd).removeSuffix("/")
}

/**
 * What to store when this bookmark takes the place of [replaced], those with the same address: only
 * the title changes. There can be several of them, saved before an address was saved only once.
 */
fun NewBookmark.replacing(replaced: List<Bookmark>): NewBookmark = copy(
    address = replaced.maxByOrNull(Bookmark::id)?.address ?: address,
    isFavorite = replaced.any(Bookmark::isFavorite),
)

/** A deleted bookmark, and the greatest id there was at that time. */
data class Deletion(val bookmark: Bookmark, val lastId: Long)

/**
 * Those of [bookmarks] whose place the deleted bookmark takes when it comes back: its address was
 * saved again since, and an address is saved only once.
 */
fun Deletion.savedAgain(bookmarks: List<Bookmark>): List<Bookmark> =
    bookmarks.filter { it.id > lastId && isSameAddress(it.address, bookmark.address) }

/**
 * The bookmarks to show, in their order: the favorites, then the others, the newest first in both
 * groups. Unless [search] is blank, only those whose title or address contains it are kept.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending(Bookmark::isFavorite).thenByDescending(Bookmark::id))

/** The first web address found in [text], or null when there is none. */
fun firstWebAddress(text: String): String? {
    var match = text.findAnyOf(SCHEMES, ignoreCase = true)
    while (match != null) {
        val (start, scheme) = match
        val candidate = text.substring(start)
            .takeWhile { !it.isWhitespace() && it !in DELIMITERS }
            .withoutTrailingPunctuation()
        if (isValidAddress(candidate)) return candidate
        match = text.findAnyOf(SCHEMES, start + scheme.length, ignoreCase = true)
    }
    return null
}

/** Closing brackets are kept when the address opens them, as in `/wiki/Kotlin_(island)`. */
private fun String.withoutTrailingPunctuation(): String {
    var result = this
    while (result.isNotEmpty()) {
        val last = result.last()
        val isUnbalanced = when (last) {
            ')' -> result.count { it == ')' } > result.count { it == '(' }
            ']' -> result.count { it == ']' } > result.count { it == '[' }
            else -> false
        }
        if (last !in TRAILING_PUNCTUATION && !isUnbalanced) break
        result = result.dropLast(1)
    }
    return result
}
