package com.example.bookmarks

/** What the user typed, once checked and trimmed. */
data class ValidBookmark(val title: String, val address: String)

/** Returns the bookmark to save, or null when the title or the address is not valid. */
fun validate(title: String, address: String): ValidBookmark? {
    val bookmark = ValidBookmark(title.trim(), address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean {
    val scheme = schemeOf(address) ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** Two addresses are the same when they only differ by the case of the scheme and of the host, or by a final `/`. */
fun isSameAddress(first: String, second: String): Boolean = comparable(first) == comparable(second)

/**
 * Returns the bookmark to store in place of those that have the same address, or of none. It keeps their address, and is
 * a favorite if one of them was. Its id is not set: it becomes the newest one.
 *
 * There can be several of them, saved before an address was saved only once.
 */
fun replacementOf(sameAddress: List<Bookmark>, saved: ValidBookmark): Bookmark = Bookmark(
    title = saved.title,
    address = sameAddress.maxByOrNull { it.id }?.address ?: saved.address,
    favorite = sameAddress.any { it.favorite },
)

/**
 * Returns the first web address of a text, or null if there is none. The punctuation of the sentence around the address
 * is not part of it.
 */
fun firstAddress(text: String): String? =
    ADDRESS.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

/** A bookmark that can be brought back, with the id of the newest bookmark when it was deleted. */
data class DeletedBookmark(val bookmark: Bookmark, val newestId: Long)

/**
 * Returns the bookmarks to remove when a deleted one is brought back: those saved since then with its address, as an
 * address is saved once.
 */
fun replacedByUndo(deleted: DeletedBookmark, bookmarks: List<Bookmark>): List<Bookmark> =
    bookmarks.filter { it.id > deleted.newestId && isSameAddress(it.address, deleted.bookmark.address) }

/**
 * Returns the bookmarks to show: those whose title or address contains the searched text, or all of them when it is
 * blank. The favorites come first, and the newest first among the favorites and among the others.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() || it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

private val SCHEMES = listOf("http://", "https://")

private val ADDRESS = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

private fun schemeOf(address: String): String? = SCHEMES.firstOrNull { address.startsWith(it, ignoreCase = true) }

private fun comparable(address: String): String {
    val scheme = schemeOf(address) ?: return address
    val rest = address.drop(scheme.length)
    val authority = rest.takeWhile { it !in "/?#" }
    // The case matters in the user and the password that can come before the host
    val host = authority.substringAfterLast('@')
    return scheme + authority.removeSuffix(host) + host.lowercase() + rest.drop(authority.length).trimEnd('/')
}


private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val extra = when (last) {
            // A closing bracket belongs to the address when it is opened in it: https://host/Kotlin_(language)
            ')' -> result.count { it == ')' } > result.count { it == '(' }
            ']' -> result.count { it == ']' } > result.count { it == '[' }
            else -> last in ".,;:!?'»”’…"
        }
        if (!extra) break
        result = result.dropLast(1)
    }
    return result
}
