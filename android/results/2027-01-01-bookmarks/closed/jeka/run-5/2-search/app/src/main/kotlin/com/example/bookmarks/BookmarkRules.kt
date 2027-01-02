package com.example.bookmarks

/** What the user is about to save. */
data class Draft(val title: String, val address: String)

/** Returns what to save, without leading and trailing spaces, or null if it is not a valid bookmark. */
fun validate(title: String, address: String): Draft? {
    val draft = Draft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it) && address.length > it.length } && address.none(Char::isWhitespace)

/** Returns the fields to show for a text shared by another application. */
fun draftFromSharedText(text: String?, subject: String?): Draft =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

/** Returns the first web address of the text, without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    WEB_ADDRESS.findAll(text)
        .map { it.groupValues[1].lowercase() + withoutTrailingPunctuation(it.groupValues[2]) }
        .firstOrNull(::isValidAddress)

/** Returns the bookmarks to show: those that match the search, the favorites first, the newest first in both groups. */
fun visibleBookmarks(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedWith(compareByDescending(Bookmark::favorite).thenByDescending(Bookmark::id))

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val opening = OPENING_BRACKETS[last]
        // A closing bracket belongs to the address if it has been opened in it.
        val isPunctuation = last in PUNCTUATION ||
            opening != null && result.count { it == last } > result.count { it == opening }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}

private val SCHEMES = listOf("http://", "https://")
private val WEB_ADDRESS = Regex("""\b(https?://)([^\s\p{Z}<>"]+)""", RegexOption.IGNORE_CASE)
private val OPENING_BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')
private const val PUNCTUATION = ".,;:!?'’”»…"
