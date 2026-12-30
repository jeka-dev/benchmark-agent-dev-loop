package com.example.bookmarks

/** What the user asks to keep: always valid, and without surrounding spaces. */
data class BookmarkDraft(val title: String, val address: String)

private val ADDRESS = Regex("""https?://[^\s\p{Z}]+""")

/** A web address inside a sentence, where quotes and angle brackets delimit it. */
private val ADDRESS_IN_TEXT = Regex("""(?<![A-Za-z0-9])https?://[^\s\p{Z}<>"]+""")

fun isValidAddress(address: String): Boolean = ADDRESS.matches(address)

/** The bookmark made of what is in the fields, or null when it is not valid. */
fun bookmarkDraftOf(title: String, address: String): BookmarkDraft? {
    val draft = BookmarkDraft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/**
 * The bookmarks to show for what is typed in the search field: the favorites, then the
 * others, the newest first in both groups. A blank [search] keeps them all.
 */
fun shownBookmarks(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending(Bookmark::isFavorite).thenByDescending(Bookmark::id))

/** The first web address of [text], without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val kept = address.substring(0, end)
        val isPunctuation = when (kept.last()) {
            '.', ',', ';', ':', '!', '?', '\'' -> true
            // A closing bracket belongs to the address when it was opened there.
            ')' -> kept.count { it == ')' } > kept.count { it == '(' }
            ']' -> kept.count { it == ']' } > kept.count { it == '[' }
            else -> false
        }
        if (!isPunctuation) return kept
        end--
    }
    return ""
}
