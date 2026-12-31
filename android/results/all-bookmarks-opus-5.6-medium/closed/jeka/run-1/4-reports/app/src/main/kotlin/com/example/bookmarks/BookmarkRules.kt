package com.example.bookmarks

import java.net.URLDecoder

/** What the user typed, or what another application sent: not checked yet. */
data class Draft(val title: String, val address: String)

data class Bookmark(val id: Long, val title: String, val address: String, val favorite: Boolean = false)

private val schemes = listOf("http://", "https://")

fun isValidAddress(address: String): Boolean =
    schemes.any { address.startsWith(it, ignoreCase = true) && address.length > it.length } && address.none(Char::isWhitespace)

private val addressParts = Regex("""(https?://(?:[^/?#]*@)?)([^/?#]*)(.*)""", RegexOption.IGNORE_CASE)

/** Whether both only differ by the case of the scheme and of the host, or by a final slash. */
fun isSameAddress(first: String, second: String): Boolean = addressKey(first) == addressKey(second)

private fun addressKey(address: String): String {
    val (start, host, end) = addressParts.matchEntire(address)?.destructured ?: return address
    val (scheme, user) = start.split("://", limit = 2) // the user name is case-sensitive
    return scheme.lowercase() + "://" + user + (host.lowercase() + end).trimEnd('/')
}

/**
 * Returns the bookmarks with the draft as the newest one, or `null` if the draft is not valid.
 *
 * A bookmark with the same address only takes the new title. The versions before 1.2.0 could save an address many
 * times: these bookmarks become a single one.
 */
fun List<Bookmark>.withDraft(draft: Draft): List<Bookmark>? {
    val title = draft.title.trim()
    val address = draft.address.trim()
    if (title.isEmpty() || !isValidAddress(address)) return null
    val (same, others) = partition { isSameAddress(it.address, address) }
    val newest = same.firstOrNull()?.copy(title = title, favorite = same.any { it.favorite })
        ?: Bookmark(id = (maxOfOrNull { it.id } ?: 0) + 1, title, address)
    return listOf(newest) + others
}

fun List<Bookmark>.withFavoriteToggled(id: Long): List<Bookmark> =
    map { if (it.id == id) it.copy(favorite = !it.favorite) else it }

/** From the bookmarks, the newest first, returns those to show: the ones that match, with the favorites first. */
fun List<Bookmark>.shown(search: String): List<Bookmark> =
    filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedByDescending { it.favorite } // stable: the newest stay first in both groups

fun draftFromSharedText(text: String?, subject: String?) =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

private val addLink = Regex("""bookmarks://add(?:/[^?#]*)?(?:\?([^#]*))?(?:#.*)?""")

/** From a link `bookmarks://add?title=...&url=...`, or `null` if it is another one. */
fun draftFromLink(link: String): Draft? {
    val query = (addLink.matchEntire(link) ?: return null).groupValues[1]
    fun parameter(name: String) =
        query.split('&').firstOrNull { it.startsWith("$name=") }?.let { decode(it.substringAfter('=')) }.orEmpty()
    return Draft(title = parameter("title"), address = parameter("url"))
}

private fun decode(value: String): String =
    try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: IllegalArgumentException) {
        value // a '%' that encodes nothing: the user corrects the field
    }

private val webAddress = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

/** The punctuation of the sentence around the address is not part of it. */
fun firstWebAddress(text: String): String? =
    webAddress.findAll(text).map { withoutTrailingPunctuation(it.value) }.firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val punctuation = when (result.last()) {
            '.', ',', ';', ':', '!', '?', '\'', '’', '”', '»', '…' -> true
            // Kept when opened in the address, as in https://en.wikipedia.org/wiki/Kotlin_(island)
            ')' -> result.count { it == ')' } > result.count { it == '(' }
            ']' -> result.count { it == ']' } > result.count { it == '[' }
            else -> false
        }
        if (!punctuation) break
        result = result.dropLast(1)
    }
    return result
}
