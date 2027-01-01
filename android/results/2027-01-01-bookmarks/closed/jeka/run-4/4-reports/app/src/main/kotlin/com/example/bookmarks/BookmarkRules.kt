package com.example.bookmarks

import java.net.URLDecoder

/** What the user enters to make a bookmark. */
data class BookmarkDraft(val title: String, val address: String)

private val ADDRESS_SCHEMES = listOf("http://", "https://")

fun isValidAddress(address: String): Boolean =
    ADDRESS_SCHEMES.any { address.startsWith(it, ignoreCase = true) && address.length > it.length } &&
        address.none { it.isWhitespace() }

/** Returns the draft as it must be saved, or `null` if it is not a valid bookmark. */
fun BookmarkDraft.normalizedOrNull(): BookmarkDraft? =
    BookmarkDraft(title.trim(), address.trim())
        .takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

/** Returns the draft to propose for a text shared by another application. */
fun draftFromSharedText(text: String?, subject: String?): BookmarkDraft =
    BookmarkDraft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

// These delimiters are never part of an address: <https://example.com>, "https://example.com"
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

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

/** Returns the draft to propose for a link `bookmarks://add?title=...&url=...`. */
fun draftFromLink(link: String): BookmarkDraft {
    val parameters = link.substringBefore('#').substringAfter('?', "").split('&')
    fun parameter(name: String) = parameters
        .firstOrNull { decoded(it.substringBefore('=')) == name }
        ?.let { decoded(it.substringAfter('=', "")) }
        .orEmpty()
    return BookmarkDraft(title = parameter("title"), address = parameter("url"))
}

private fun decoded(text: String): String =
    try {
        URLDecoder.decode(text, "UTF-8")
    } catch (_: IllegalArgumentException) {
        text // Not encoded, as in `title=100%`
    }

/** Two addresses are the same if they only differ by the case of the scheme and of the host, or by a final `/`. */
fun isSameAddress(a: String, b: String): Boolean = comparable(a) == comparable(b)

private fun comparable(address: String): String {
    val hostStart = address.indexOf("://") + 3
    val authorityEnd = address.indexOfAny(charArrayOf('/', '?', '#'), hostStart).let { if (it < 0) address.length else it }
    val authority = address.substring(hostStart, authorityEnd)
    // The case matters in the user and the password that may come before the host
    val user = authority.substring(0, authority.lastIndexOf('@') + 1)
    return address.substring(0, hostStart).lowercase() +
        user +
        authority.substring(user.length).lowercase() +
        address.substring(authorityEnd).trimEnd('/')
}

/**
 * Returns the bookmark to save for this valid draft, in place of `replaced`, the bookmarks that have the same address.
 * There may be several of them, as the version 1.1.0 of the application accepted it.
 */
fun BookmarkDraft.toBookmark(replaced: List<Bookmark>): Bookmark =
    Bookmark(
        title = title,
        address = replaced.maxByOrNull { it.id }?.address ?: address,
        favorite = replaced.any { it.favorite },
    )

/** A deletion that can be undone. `newestId` is the id of the newest bookmark when it was made. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

/**
 * Tells if `other` must leave its place to the deleted bookmark when it comes back: it has the same address, and was
 * saved after the deletion. Those that were already beside the deleted bookmark stay.
 */
fun Deletion.replacesWhenUndone(other: Bookmark): Boolean =
    other.id > newestId && isSameAddress(other.address, bookmark.address)
