package com.example.bookmarks

/** What the user enters, or what another application shares. */
data class BookmarkDraft(val title: String, val address: String)

private val WEB_ADDRESS = Regex("""https?://[^\s\p{Z}<>"]+""")

private const val TRAILING_PUNCTUATION = ".,;:!?'"

fun isValidAddress(address: String): Boolean {
    val rest = when {
        address.startsWith("http://") -> address.removePrefix("http://")
        address.startsWith("https://") -> address.removePrefix("https://")
        else -> return false
    }
    return rest.isNotEmpty() && rest.none { it.isWhitespace() }
}

/** The bookmark to save, without leading and trailing spaces, or `null` when it is invalid. */
fun validBookmark(title: String, address: String): BookmarkDraft? =
    BookmarkDraft(title.trim(), address.trim())
        .takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

/**
 * The bookmarks to show: those whose title or address contains [search], whatever the case, or all of them when it is
 * blank. The favorites come first, and the newest first among the favorites and among the others.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

/** What to propose to the user when another application shares [text], with an optional [subject]. */
fun draftFromSharedText(text: String?, subject: String?) = BookmarkDraft(
    title = subject.orEmpty().trim(),
    address = firstWebAddress(text.orEmpty()).orEmpty(),
)

/** The first web address of [text], without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    WEB_ADDRESS.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty() && (
            result.last() in TRAILING_PUNCTUATION ||
                result.endsWithUnopened('(', ')') ||
                result.endsWithUnopened('[', ']')
            )
    ) {
        result = result.dropLast(1)
    }
    return result
}

/** A closing bracket belongs to the address only if the address also opens it: `/wiki/Kotlin_(language)`. */
private fun String.endsWithUnopened(open: Char, close: Char): Boolean =
    last() == close && count { it == close } > count { it == open }
