package com.example.bookmarks

private val SCHEMES = listOf("http://", "https://")

/** A candidate address in a free text. It stops at spaces, and at the characters that delimit an address. */
private val ADDRESS_IN_TEXT = Regex("""(?<![A-Za-z0-9])https?://[^\s\p{Z}<>"]+""")

private const val TRAILING_PUNCTUATION = ".,;:!?'\u2026\u2019\u201D\u00BB"
private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** True for `http://` or `https://`, followed by at least one character, without any space. */
fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it) && address.length > it.length } && address.none { it.isWhitespace() }

/** The bookmark to save for what is typed in the fields, or null if it is not valid. */
fun bookmarkOf(title: String, address: String): Bookmark? {
    val bookmark = Bookmark(title = title.trim(), address = address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/**
 * The bookmarks to show: those whose title or address contains [search], whatever the case, or all of them if it is blank.
 * The favorites come first, then the others; the newest first in both groups.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedWith(compareByDescending<Bookmark> { it.isFavorite }.thenByDescending { it.id })

/** The first web address of [text], without the punctuation of the sentence around it, or null if there is none. */
fun firstAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val opening = BRACKETS[last]
        // A closing bracket belongs to the address when it is opened there, as in `/wiki/Kotlin_(island)`
        val isPunctuation =
            if (opening == null) last in TRAILING_PUNCTUATION
            else result.count { it == last } > result.count { it == opening }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}
