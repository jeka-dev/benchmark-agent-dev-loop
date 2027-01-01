package com.example.bookmarks

private val SCHEMES = listOf("http://", "https://")

private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""")

private const val TRAILING_PUNCTUATION = ".,;:!?'…’”»"

private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** An address starts with `http://` or `https://`, followed by at least one character, without any space. */
fun isValidAddress(address: String): Boolean =
    address.none(Char::isWhitespace) && SCHEMES.any { address.startsWith(it) && address.length > it.length }

/** The bookmark to save for what the user typed, or null if it is not valid. */
fun bookmarkOf(title: String, address: String): Bookmark? {
    val bookmark = Bookmark(title = title.trim(), address = address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/** The first web address of a text, without the punctuation of the sentence around it, or null if there is none. */
fun firstAddressIn(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty() && endsWithPunctuation(result)) {
        result = result.dropLast(1)
    }
    return result
}

/** A closing bracket belongs to the address when it is opened in it, as in `https://host/Kotlin_(language)`. */
private fun endsWithPunctuation(address: String): Boolean {
    val last = address.last()
    val opening = BRACKETS[last] ?: return last in TRAILING_PUNCTUATION
    return address.count { it == last } > address.count { it == opening }
}

/**
 * The bookmarks to list, among [newestFirst]: those whose title or address contains [search], whatever the case, or all
 * of them if it is blank. The favorites come first, and the newest first in both groups.
 */
fun bookmarksToShow(newestFirst: List<Bookmark>, search: String): List<Bookmark> =
    newestFirst
        .filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedByDescending { it.favorite } // A stable sort: it keeps the order in each group
