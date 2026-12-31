package com.example.bookmarks

/** What the user typed, or what another application shared: not checked yet. */
data class Draft(val title: String, val address: String)

data class Bookmark(val id: Long, val title: String, val address: String, val favorite: Boolean = false)

private val schemes = listOf("http://", "https://")

fun isValidAddress(address: String): Boolean =
    schemes.any { address.startsWith(it) && address.length > it.length } && address.none(Char::isWhitespace)

/** Returns the bookmarks with the draft added as the newest one, or `null` if the draft is not valid. */
fun List<Bookmark>.withDraft(draft: Draft): List<Bookmark>? {
    val title = draft.title.trim()
    val address = draft.address.trim()
    if (title.isEmpty() || !isValidAddress(address)) return null
    val id = (maxOfOrNull { it.id } ?: 0) + 1
    return listOf(Bookmark(id, title, address)) + this
}

fun List<Bookmark>.withFavoriteToggled(id: Long): List<Bookmark> =
    map { if (it.id == id) it.copy(favorite = !it.favorite) else it }

/** From the bookmarks, the newest first, returns those to show: the ones that match, with the favorites first. */
fun List<Bookmark>.shown(search: String): List<Bookmark> =
    filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedByDescending { it.favorite } // stable: the newest stay first in both groups

fun draftFromSharedText(text: String?, subject: String?) =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

private val webAddress = Regex("""https?://[^\s\p{Z}<>"]+""")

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
