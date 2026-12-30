package com.example.bookmarks

/** What the user wants to keep, once checked and cleaned. */
data class NewBookmark(
    val title: String,
    val address: String,
    val isFavorite: Boolean = false,
)

/** A [bookmark] which can come back. [newestId] is the highest id in the list when it was deleted. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

private val validAddress = Regex("""https?://[^\s\p{Z}]+""", RegexOption.IGNORE_CASE)

// In a text, an address also ends at the delimiters which commonly surround it.
private val addressInText = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

// The scheme, the user if any, the host with its port, then all the rest.
private val addressParts = Regex("""([^:]+://)([^/?#]*@)?([^/?#]*)(.*)""")

private const val TRAILING_PUNCTUATION = ".,;:!?'"
private val brackets = mapOf(')' to '(', ']' to '[', '}' to '{')

fun isValidAddress(address: String): Boolean = validAddress.matches(address)

/** Returns the bookmark to keep, without surrounding spaces, or null when the input is not valid. */
fun newBookmarkOrNull(title: String, address: String): NewBookmark? {
    val bookmark = NewBookmark(title.trim(), address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/**
 * Whether two valid addresses are the same: the case of the scheme and of the host doesn't matter,
 * nor does a slash at the end.
 */
fun isSameAddress(first: String, second: String): Boolean =
    comparableAddress(first) == comparableAddress(second)

private fun comparableAddress(address: String): String {
    val (scheme, user, host, rest) = addressParts.matchEntire(address)?.destructured ?: return address
    return scheme.lowercase() + user + host.lowercase() + rest.removeSuffix("/")
}

/**
 * Returns this bookmark as it replaces [existing], the bookmarks which have the same address, given
 * the newest first: only the title changes.
 *
 * There may be several of them, saved by a version which didn't compare the addresses.
 */
fun NewBookmark.replacing(existing: List<Bookmark>): NewBookmark =
    if (existing.isEmpty()) {
        this
    } else {
        copy(address = existing.first().address, isFavorite = existing.any { it.isFavorite })
    }

/**
 * Returns those of [bookmarks] which have to leave when [deletion] is undone, for the address to be
 * in the list once: those saved with the same address since the deletion.
 */
fun replacedByUndo(bookmarks: List<Bookmark>, deletion: Deletion): List<Bookmark> =
    bookmarks.filter {
        it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address)
    }

/**
 * Returns the bookmarks to show among [bookmarks], given the newest first: those whose title or
 * address contains [search], unless it is blank, with the favorites before the others.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { search.isBlank() || it.contains(search) }
        // The sort is stable: the newest stay first among the favorites, and among the others.
        .sortedByDescending { it.isFavorite }

private fun Bookmark.contains(search: String): Boolean =
    title.contains(search, ignoreCase = true) || address.contains(search, ignoreCase = true)

/** Returns the first valid address of [text], without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    addressInText.findAll(text)
        .map { it.value.withoutTrailingPunctuation() }
        .firstOrNull(::isValidAddress)

private fun String.withoutTrailingPunctuation(): String {
    var end = length
    while (end > 0) {
        val last = this[end - 1]
        val opening = brackets[last]
        val belongsToSentence = if (opening == null) {
            last in TRAILING_PUNCTUATION
        } else {
            // A closing bracket is part of the address when the address also opens it.
            val candidate = substring(0, end)
            candidate.count { it == last } > candidate.count { it == opening }
        }
        if (!belongsToSentence) break
        end--
    }
    return substring(0, end)
}
