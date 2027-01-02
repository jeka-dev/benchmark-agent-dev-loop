package com.example.bookmarks

import java.net.URLDecoder

/** What the user is about to save. */
data class Draft(val title: String, val address: String)

/** Returns what to save, without leading and trailing spaces, or null if it is not a valid bookmark. */
fun validate(title: String, address: String): Draft? {
    val draft = Draft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it, ignoreCase = true) && address.length > it.length } && address.none(Char::isWhitespace)

/** Tells if the addresses only differ by the case of the scheme and of the host, or by a `/` at the end. */
fun isSameAddress(address: String, other: String): Boolean = comparable(address) == comparable(other)

private fun comparable(address: String): String {
    val hostStart = address.indexOf("://") + 3
    val hostEnd = address.indexOfAny(charArrayOf('/', '?', '#'), hostStart).let { if (it < 0) address.length else it }
    val authority = address.substring(hostStart, hostEnd)
    // The case of a user name, as in https://user@host, matters.
    val user = authority.substring(0, authority.lastIndexOf('@') + 1)
    val host = authority.substring(user.length)
    return address.substring(0, hostStart).lowercase() + user + host.lowercase() + address.substring(hostEnd).trimEnd('/')
}

/** Returns the bookmark to save in place of [same], the ones that already have this address, if any. */
fun bookmarkToSave(draft: Draft, same: List<Bookmark>): Bookmark = Bookmark(
    title = draft.title,
    address = same.maxByOrNull(Bookmark::id)?.address ?: draft.address,
    favorite = same.any(Bookmark::favorite),
)

/** A bookmark that can be brought back. [newestId] is the one of the newest bookmark when it was deleted. */
data class DeletedBookmark(val bookmark: Bookmark, val newestId: Long)

/**
 * Returns the bookmarks that leave the list when the deleted one comes back: those saved since with its address, as an
 * address is saved once. The older ones stay: they were already in the list with it.
 */
fun replacedByRestored(deleted: DeletedBookmark, current: List<Bookmark>): List<Bookmark> =
    current.filter { it.id > deleted.newestId && isSameAddress(it.address, deleted.bookmark.address) }

/** Returns the fields to show for a link `bookmarks://add?title=...&url=...`. */
fun draftFromLink(link: String): Draft {
    val parameters = link.substringBefore('#').substringAfter('?', "").split('&')
    fun parameter(name: String) =
        parameters.firstOrNull { it.startsWith("$name=") }?.let { decode(it.substringAfter('=')) }.orEmpty()
    return Draft(title = parameter("title"), address = parameter("url"))
}

/** A link comes from any application: one badly encoded is shown as it is. */
private fun decode(value: String): String =
    try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: IllegalArgumentException) {
        value
    }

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
