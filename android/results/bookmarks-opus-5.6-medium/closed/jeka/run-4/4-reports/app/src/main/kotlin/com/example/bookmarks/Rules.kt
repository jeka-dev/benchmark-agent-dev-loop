package com.example.bookmarks

private val SCHEMES = listOf("http://", "https://")

/** A candidate address in a free text. It stops at spaces, and at the characters that delimit an address. */
private val ADDRESS_IN_TEXT = Regex("""(?<![A-Za-z0-9])https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

private const val TRAILING_PUNCTUATION = ".,;:!?'\u2026\u2019\u201D\u00BB"
private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** True for `http://` or `https://`, whatever the case, followed by at least one character, without any space. */
fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it, ignoreCase = true) && address.length > it.length } && address.none { it.isWhitespace() }

/** The bookmark to save for what is typed in the fields, or null if it is not valid. */
fun bookmarkOf(title: String, address: String): Bookmark? {
    val bookmark = Bookmark(title = title.trim(), address = address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/** True if they only differ by the case of the scheme and of the host, or by a `/` at the end. Both must be valid. */
fun isSameAddress(address: String, other: String): Boolean = comparable(address) == comparable(other)

private fun comparable(address: String): String {
    val hostStart = address.indexOf("://") + 3
    val hostEnd = address.indexOfAny(charArrayOf('/', '?', '#'), hostStart).let { if (it < 0) address.length else it }
    // The case matters in the `user:password@` that may precede the host
    val userEnd = address.substring(hostStart, hostEnd).lastIndexOf('@') + 1 + hostStart
    return address.substring(0, hostStart).lowercase() +
        address.substring(hostStart, userEnd) +
        (address.substring(userEnd, hostEnd).lowercase() + address.substring(hostEnd)).trimEnd('/')
}

/**
 * What to save for [bookmark] in place of [replaced], the bookmarks that have the same address: only the title changes.
 * They may be several, as the former versions accepted the same address many times.
 */
fun bookmarkReplacing(replaced: List<Bookmark>, bookmark: Bookmark): Bookmark {
    val newest = replaced.maxByOrNull { it.id } ?: return bookmark
    return bookmark.copy(address = newest.address, isFavorite = replaced.any { it.isFavorite })
}

/** A deleted bookmark, with the id of the newest bookmark at that time. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

/**
 * The bookmarks that give way to the deleted one when it is brought back: its address may have been saved again meanwhile.
 * Those with the same address that were already beside it, from the former versions, stay.
 */
fun savedAgainSince(deletion: Deletion, bookmarks: List<Bookmark>): List<Bookmark> =
    bookmarks.filter { it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address) }

/**
 * The bookmarks to show: those whose title or address contains [search], whatever the case, or all of them if it is blank.
 * The favorites come first, then the others; the newest first in both groups.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedWith(compareByDescending<Bookmark> { it.isFavorite }.thenByDescending { it.id })

/** The first web address of [text], without the punctuation of the sentence around it, or null if there is none. */
fun firstAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val opening = BRACKETS[last]
        // A closing bracket belongs to the address when it is opened there, as in `/wiki/Kotlin_(island)`
        val isPunctuation =
            if (opening == null) last in TRAILING_PUNCTUATION
            else result.count { it == last } > result.count { it == opening }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}
