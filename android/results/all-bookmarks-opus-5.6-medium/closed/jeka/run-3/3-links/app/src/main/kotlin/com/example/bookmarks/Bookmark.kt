package com.example.bookmarks

/** The rules of the application. No Android class here, so that they are tested on the JVM. */
data class Bookmark(val id: Long, val title: String, val address: String, val favorite: Boolean = false)

/** What fills the fields when another application shares a text, or opens a link. */
data class Draft(val title: String, val address: String)

fun isValidAddress(address: String): Boolean {
    val scheme = listOf("http://", "https://").find { address.startsWith(it, ignoreCase = true) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** The same for two addresses that only differ by the case of the scheme and of the host, or by a `/` at the end. */
private fun addressKey(address: String): String {
    val hostStart = address.indexOf("://") + 3
    val authorityEnd = address.indexOfAny(charArrayOf('/', '?', '#'), hostStart).let { if (it < 0) address.length else it }
    val authority = address.substring(hostStart, authorityEnd)
    // The case matters in what may precede the host: user:password@host
    val user = authority.substringBeforeLast('@', missingDelimiterValue = "")
    val host = authority.substring(user.length).lowercase()
    return (address.take(hostStart).lowercase() + user + host + address.substring(authorityEnd)).trimEnd('/')
}

/**
 * Returns the list with the bookmark at first, or `null` if the title or the address is not valid.
 * If the address is already in the list, its bookmark takes the new title and moves at first.
 */
fun List<Bookmark>.plusBookmark(title: String, address: String): List<Bookmark>? {
    val trimmedTitle = title.trim()
    val trimmedAddress = address.trim()
    if (trimmedTitle.isEmpty() || !isValidAddress(trimmedAddress)) return null
    val key = addressKey(trimmedAddress)
    // Several only if they come from a version that did not check it: they become one
    val (same, others) = partition { addressKey(it.address) == key }
    val saved = same.firstOrNull()?.copy(title = trimmedTitle, favorite = same.any { it.favorite })
        ?: Bookmark(id = (maxOfOrNull { it.id } ?: 0) + 1, trimmedTitle, trimmedAddress)
    return listOf(saved) + others
}

fun List<Bookmark>.minusBookmark(id: Long): List<Bookmark> = filterNot { it.id == id }

/** Makes the bookmark a favorite, or an ordinary one again. It keeps its place among the newest. */
fun List<Bookmark>.toggleFavorite(id: Long): List<Bookmark> =
    map { if (it.id == id) it.copy(favorite = !it.favorite) else it }

/** What the screen shows of a list with the newest first: the bookmarks that match, the favorites before the others. */
fun List<Bookmark>.shownFor(search: String): List<Bookmark> =
    filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedByDescending { it.favorite } // stable: the newest stay first in both groups

fun draftOf(sharedText: String?, subject: String?) = Draft(
    title = subject.orEmpty().trim(),
    address = firstAddressIn(sharedText.orEmpty()).orEmpty(),
)

// \p{Z}: the Unicode spaces, that \s does not include on the JVM
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

/** The first web address of a text, without the punctuation of the sentence that surrounds it. */
fun firstAddressIn(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text).map { withoutTrailingPunctuation(it.value) }.firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val isPunctuation = when (last) {
            // An address may end with a bracket that it opens itself: https://en.wikipedia.org/wiki/Kotlin_(island)
            ')' -> result.count { it == ')' } > result.count { it == '(' }
            ']' -> result.count { it == ']' } > result.count { it == '[' }
            else -> last in ".,;:!?'’”»…"
        }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}
