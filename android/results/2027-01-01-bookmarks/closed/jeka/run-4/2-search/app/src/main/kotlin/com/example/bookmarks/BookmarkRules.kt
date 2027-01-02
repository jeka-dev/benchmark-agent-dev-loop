package com.example.bookmarks

/** What the user enters to make a bookmark. */
data class BookmarkDraft(val title: String, val address: String)

private val ADDRESS_SCHEMES = listOf("http://", "https://")

fun isValidAddress(address: String): Boolean =
    ADDRESS_SCHEMES.any { address.startsWith(it) && address.length > it.length } &&
        address.none { it.isWhitespace() }

/** Returns the draft as it must be saved, or `null` if it is not a valid bookmark. */
fun BookmarkDraft.normalizedOrNull(): BookmarkDraft? =
    BookmarkDraft(title.trim(), address.trim())
        .takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

/** Returns the draft to propose for a text shared by another application. */
fun draftFromSharedText(text: String?, subject: String?): BookmarkDraft =
    BookmarkDraft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

// These delimiters are never part of an address: <https://example.com>, "https://example.com"
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""")

private const val CLOSING_PUNCTUATION = ".,;:!?'…”’»"

private fun firstWebAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutSentencePunctuation(it.value) }
        .firstOrNull(::isValidAddress)

/** Removes the end of `address` that belongs to the sentence around it, as in `(see https://example.com).` */
private fun withoutSentencePunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val last = address[end - 1]
        val isPunctuation = last in CLOSING_PUNCTUATION ||
            last == ')' && isUnbalanced(address, end, '(', ')') ||
            last == ']' && isUnbalanced(address, end, '[', ']')
        if (!isPunctuation) break
        end--
    }
    return address.substring(0, end)
}

private fun isUnbalanced(address: String, end: Int, open: Char, close: Char): Boolean {
    val kept = address.substring(0, end)
    return kept.count { it == close } > kept.count { it == open }
}

/**
 * Returns the bookmarks to show: those whose title or address contains `search`, whatever the case, or all of them
 * if it is blank. The favorites come first, and the newest first among the favorites and among the others.
 */
fun List<Bookmark>.toShow(search: String): List<Bookmark> =
    filter {
        search.isBlank() ||
            it.title.contains(search, ignoreCase = true) ||
            it.address.contains(search, ignoreCase = true)
    }.sortedWith(compareByDescending(Bookmark::favorite).thenByDescending(Bookmark::id))
