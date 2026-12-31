package com.example.bookmarks

/** What the user typed, once checked and trimmed. */
data class ValidBookmark(val title: String, val address: String)

/** Returns the bookmark to save, or null when the title or the address is not valid. */
fun validate(title: String, address: String): ValidBookmark? {
    val bookmark = ValidBookmark(title.trim(), address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean {
    val scheme = SCHEMES.firstOrNull { address.startsWith(it) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/**
 * Returns the first web address of a text, or null if there is none. The punctuation of the sentence around the address
 * is not part of it.
 */
fun firstAddress(text: String): String? =
    ADDRESS.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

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

private val ADDRESS = Regex("""https?://[^\s\p{Z}<>"]+""")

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
