package com.example.bookmarks

/** What the user typed, once accepted: trimmed, with a non-blank title and a valid address. */
data class ValidBookmark(val title: String, val address: String)

/** Returns the bookmark to save, or null when the title or the address is not valid. */
fun validateBookmark(title: String, address: String): ValidBookmark? {
    val trimmedTitle = title.trim()
    val trimmedAddress = address.trim()
    return if (trimmedTitle.isNotEmpty() && isValidAddress(trimmedAddress)) {
        ValidBookmark(trimmedTitle, trimmedAddress)
    } else {
        null
    }
}

fun isValidAddress(address: String): Boolean {
    val scheme = SCHEMES.firstOrNull { address.startsWith(it, ignoreCase = true) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** Returns the first web address of a text, without the punctuation of the sentence around it, or null. */
fun findFirstAddress(text: String): String? =
    ADDRESS_CANDIDATE.findAll(text)
        .map { dropSurroundingPunctuation(it.value) }
        .firstOrNull { isValidAddress(it) }

/**
 * Returns the bookmarks to show: those whose title or address contains the search, whatever the case, or all of them when
 * the search is blank. The favorites come first, and the newest first among the favorites and among the others.
 */
fun visibleBookmarks(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        // The generated ids always increase.
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

/** Tells if two valid addresses only differ by the case of the scheme and of the host, or by the `/` at the end. */
fun isSameAddress(address: String, other: String): Boolean = comparableAddress(address) == comparableAddress(other)

/**
 * Returns the bookmark to save as the newest one, in place of [sameAddress]: the bookmarks already saved with this address,
 * the newest first. There can be several of them, saved before version 1.2.0 of the application.
 */
fun mergeBookmark(valid: ValidBookmark, sameAddress: List<Bookmark>): Bookmark =
    Bookmark(
        title = valid.title,
        address = sameAddress.firstOrNull()?.address ?: valid.address,
        favorite = sameAddress.any { it.favorite },
    )

private fun comparableAddress(address: String): String {
    val hostAndRest = address.substringAfter("://")
    val authority = hostAndRest.takeWhile { it !in "/?#" }
    // The user and password, before the host, are case-sensitive.
    val hostStart = authority.lastIndexOf('@') + 1
    return address.substringBefore("://").lowercase() + "://" +
        (authority.take(hostStart) + authority.drop(hostStart).lowercase() + hostAndRest.drop(authority.length)).trimEnd('/')
}

private val SCHEMES = listOf("http://", "https://")

// \p{Z} adds the non-ASCII spaces, that \s ignores on the JVM.
private val ADDRESS_CANDIDATE = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

private fun dropSurroundingPunctuation(candidate: String): String {
    var address = candidate
    while (address.isNotEmpty()) {
        val last = address.last()
        val isPunctuation = when (last) {
            // A closing bracket belongs to the address when it is opened there, as in /wiki/Kotlin_(language)
            ')' -> address.count { it == ')' } > address.count { it == '(' }
            ']' -> address.count { it == ']' } > address.count { it == '[' }
            else -> last in ".,;:!?'”’»…"
        }
        if (!isPunctuation) break
        address = address.dropLast(1)
    }
    return address
}
