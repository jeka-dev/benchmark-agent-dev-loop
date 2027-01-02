package com.example.bookmarks

private val SCHEMES = listOf("http://", "https://")

private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

private const val TRAILING_PUNCTUATION = ".,;:!?'…’”»"

private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** An address starts with `http://` or `https://`, in any case, followed by at least one character, without any space. */
fun isValidAddress(address: String): Boolean =
    address.none(Char::isWhitespace) && SCHEMES.any { address.startsWith(it, ignoreCase = true) && address.length > it.length }

/** The bookmark to save for what the user typed, or null if it is not valid. */
fun bookmarkOf(title: String, address: String): Bookmark? {
    val bookmark = Bookmark(title = title.trim(), address = address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/** The first web address of a text, without the punctuation of the sentence around it, or null if there is none. */
fun firstAddressIn(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty() && endsWithPunctuation(result)) {
        result = result.dropLast(1)
    }
    return result
}

/** A closing bracket belongs to the address when it is opened in it, as in `https://host/Kotlin_(language)`. */
private fun endsWithPunctuation(address: String): Boolean {
    val last = address.last()
    val opening = BRACKETS[last] ?: return last in TRAILING_PUNCTUATION
    return address.count { it == last } > address.count { it == opening }
}

/**
 * The bookmarks to list, among [newestFirst]: those whose title or address contains [search], whatever the case, or all
 * of them if it is blank. The favorites come first, and the newest first in both groups.
 */
fun bookmarksToShow(newestFirst: List<Bookmark>, search: String): List<Bookmark> =
    newestFirst
        .filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedByDescending { it.favorite } // A stable sort: it keeps the order in each group

/** Two addresses are the same when they only differ by the case of the scheme and of the host, or by a final `/`. */
fun isSameAddress(one: String, other: String): Boolean = comparable(one) == comparable(other)

private fun comparable(address: String): String {
    val scheme = address.substringBefore("://")
    val rest = address.substringAfter("://")
    val authority = rest.takeWhile { it !in "/?#" }
    // The user name and password that may precede the host are case-sensitive
    val host = authority.substringAfterLast('@')
    val user = authority.removeSuffix(host)
    val path = rest.removePrefix(authority)
    return scheme.lowercase() + "://" + (user + host.lowercase() + path).trimEnd('/')
}

/**
 * What to save for [bookmark] in place of [replaced], the bookmarks that already have its address, the newest first.
 * Only the title changes. There may be several of them, as the first versions saved an address many times.
 */
fun bookmarkReplacing(replaced: List<Bookmark>, bookmark: Bookmark): Bookmark =
    bookmark.copy(
        address = replaced.firstOrNull()?.address ?: bookmark.address,
        favorite = bookmark.favorite || replaced.any { it.favorite },
    )

/** A deletion that can be undone. [newestId] is the id of the newest bookmark when it was made. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

/**
 * Among [saved], what gives way to the deleted bookmark when it comes back: its address, if it was saved again since the
 * deletion. The older bookmarks with the same address, left by the first versions, are not concerned.
 */
fun replacedByUndo(deletion: Deletion, saved: List<Bookmark>): List<Bookmark> =
    saved.filter { it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address) }
