package com.example.bookmarks

private val ADDRESS_SCHEMES = listOf("http://", "https://")

// \p{Z} adds the Unicode spaces, such as the non-breaking one, that \s misses on the JVM.
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""")

private const val SENTENCE_PUNCTUATION = ".,;:!?'’”»…"

/** What the user has entered, once checked and cleaned. */
data class BookmarkInput(val title: String, val address: String)

/** Returns the bookmark to save, without its surrounding spaces, or null when it is not valid. */
fun checkBookmark(title: String, address: String): BookmarkInput? {
    val input = BookmarkInput(title.trim(), address.trim())
    return input.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean =
    ADDRESS_SCHEMES.any { address.startsWith(it) && address.length > it.length } &&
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
