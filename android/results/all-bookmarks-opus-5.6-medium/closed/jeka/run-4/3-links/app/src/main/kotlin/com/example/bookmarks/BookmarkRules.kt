package com.example.bookmarks

private val VALID_ADDRESS = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

// Brackets and quotes surround an address in a text, they are not part of it.
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

/** The bookmark for what was typed, without surrounding spaces, or `null` when it is not valid. */
fun bookmarkOf(title: String, address: String): Bookmark? {
    val trimmedTitle = title.trim()
    val trimmedAddress = address.trim()
    if (trimmedTitle.isEmpty() || !isValidAddress(trimmedAddress)) return null
    return Bookmark(title = trimmedTitle, address = trimmedAddress)
}

fun isValidAddress(address: String): Boolean =
    VALID_ADDRESS.matches(address) && address.none(Char::isWhitespace)

/** Whether two addresses only differ by the case of `http` and of the host, or by a `/` at the end. */
fun isSameAddress(one: String, other: String): Boolean = comparable(one) == comparable(other)

private fun comparable(address: String): String {
    val scheme = address.substringBefore("://")
    val rest = address.substringAfter("://")
    val authority = rest.takeWhile { it !in "/?#" }
    // A user name or a password may come before the host, and their case matters.
    val user = authority.substring(0, authority.lastIndexOf('@') + 1)
    val host = authority.removePrefix(user)
    val afterHost = rest.removePrefix(authority)
    return scheme.lowercase() + "://" + (user + host.lowercase() + afterHost).trimEnd('/')
}

/**
 * What to save instead of this bookmark and of the [former] ones, which have the same address.
 * There may be several of them, as version 1.1.0 of the application did not compare the addresses.
 */
fun Bookmark.replacing(former: List<Bookmark>): Bookmark {
    val newest = former.maxByOrNull { it.id } ?: return this
    return copy(address = newest.address, favorite = former.any { it.favorite })
}

/** What the list shows: the bookmarks that match the search, favorites first, then the newest first. */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { search.isBlank() || it.contains(search) }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

private fun Bookmark.contains(search: String): Boolean =
    title.contains(search, ignoreCase = true) || address.contains(search, ignoreCase = true)

/** The first web address of a text, without the punctuation of the sentence around it, or `null`. */
fun firstWebAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val isPunctuation = when (val last = result.last()) {
            '.', ',', ';', ':', '!', '?', '\'' -> true
            // Kept when opened inside the address, as in https://en.wikipedia.org/wiki/Kotlin_(language)
            ')' -> result.count { it == last } > result.count { it == '(' }
            ']' -> result.count { it == last } > result.count { it == '[' }
            else -> false
        }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}
