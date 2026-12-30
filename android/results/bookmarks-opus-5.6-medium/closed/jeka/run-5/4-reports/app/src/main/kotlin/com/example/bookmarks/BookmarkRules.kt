package com.example.bookmarks

import java.net.URLDecoder

/** The content of the two fields. */
data class Draft(val title: String, val address: String)

private val SCHEMES = listOf("http://", "https://")

private val WEB_ADDRESS = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

private const val CLOSING_PUNCTUATION = ".,;:!?'’”»…"

private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** Returns what to save, without leading and trailing spaces, or `null` if the bookmark is invalid. */
fun validBookmark(title: String, address: String): Draft? =
    Draft(title.trim(), address.trim()).takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

fun isValidAddress(address: String): Boolean {
    val scheme = schemeOf(address) ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

private fun schemeOf(address: String): String? = SCHEMES.find { address.startsWith(it, ignoreCase = true) }

/** Tells if the addresses only differ by the case of the scheme and of the host, or by a `/` at the end. */
fun isSameAddress(address: String, other: String): Boolean = comparable(address) == comparable(other)

private fun comparable(address: String): String {
    val scheme = schemeOf(address) ?: return address
    val afterScheme = address.drop(scheme.length)
    val authority = afterScheme.takeWhile { it !in "/?#" }
    // The case matters in what may come before the host, as in user:password@host
    val host = authority.substringAfterLast('@')
    val beforeHost = authority.removeSuffix(host)
    val afterHost = afterScheme.drop(authority.length)
    return scheme + (beforeHost + host.lowercase() + afterHost).trimEnd('/')
}

/**
 * Returns the bookmark to save as the newest one, in place of those that already have its address.
 * There may be several of them, as the first versions of the application didn't look for them.
 */
fun bookmarkToSave(draft: Draft, sameAddress: List<Bookmark>): Bookmark =
    Bookmark(
        title = draft.title,
        address = sameAddress.maxByOrNull { it.id }?.address ?: draft.address,
        favorite = sameAddress.any { it.favorite },
    )

/** A deletion that can be undone. The bookmarks saved after it have an id greater than [newestId]. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

/**
 * Returns the bookmarks that the deleted one replaces when it comes back: its address may have been saved again since,
 * and an address is saved once.
 */
fun replacedByUndo(deletion: Deletion, bookmarks: List<Bookmark>): List<Bookmark> =
    bookmarks.filter { it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address) }

/** Returns the bookmarks to show: those that match the search, the favorites first, the newest first in both groups. */
fun visibleBookmarks(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { matches(it, search) }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

private fun matches(bookmark: Bookmark, search: String): Boolean =
    search.isBlank() ||
        bookmark.title.contains(search, ignoreCase = true) ||
        bookmark.address.contains(search, ignoreCase = true)

/** Returns what the fields hold when another application shares a text. */
fun draftOfSharedText(text: String?, subject: String?): Draft =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

/** Returns what the fields hold when a link `bookmarks://add?title=...&url=...` is opened, from its encoded query. */
fun draftOfLink(query: String?): Draft {
    val parameters = query.orEmpty().split('&')
    fun parameter(name: String) =
        parameters.find { it.substringBefore('=') == name }?.substringAfter('=', "")?.let(::decode).orEmpty()
    return Draft(title = parameter("title"), address = parameter("url"))
}

private fun decode(value: String): String =
    try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: IllegalArgumentException) {
        value // Not encoded, as in "100%"
    }

/** Returns the first web address of the text, without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    WEB_ADDRESS.findAll(text).map { withoutClosingPunctuation(it.value) }.firstOrNull(::isValidAddress)

private fun withoutClosingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val opening = BRACKETS[last]
        // A closing bracket belongs to the address when it is opened there, as in .../Kotlin_(language)
        val isAround = if (opening == null) last in CLOSING_PUNCTUATION
            else result.count { it == last } > result.count { it == opening }
        if (!isAround) break
        result = result.dropLast(1)
    }
    return result
}
