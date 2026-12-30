package com.example.bookmarks

/** A bookmark to save: its title and its address are trimmed and valid. */
data class BookmarkDraft(val title: String, val address: String, val isFavorite: Boolean = false)

/** A saved bookmark. The newer it is, the greater its [id]. */
data class Bookmark(
    val id: Long,
    val title: String,
    val address: String,
    val isFavorite: Boolean = false,
)

private val SCHEMES = listOf("http://", "https://")

/** A deleted bookmark, and the greatest id of the list when it was deleted. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

/** `<`, `>` and `"` never belong to an address: they delimit it in a text. */
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

private const val CLOSING_PUNCTUATION = ".,;:!?'…。，、；：！？»”’）」』】"
private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it, ignoreCase = true) && address.length > it.length } &&
        address.none(Char::isWhitespace)

/** Returns the bookmark to save, or null when the title or the address is not acceptable. */
fun validateBookmark(title: String, address: String): BookmarkDraft? {
    val draft = BookmarkDraft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/** Whether two valid addresses only differ by the case of the scheme and of the host, or by a final `/`. */
fun isSameAddress(first: String, second: String): Boolean = addressKey(first) == addressKey(second)

private fun addressKey(address: String): String {
    val schemeEnd = address.indexOf("://") + 3
    val hostEnd = address.indexOfAny(charArrayOf('/', '?', '#'), schemeEnd)
        .let { if (it == -1) address.length else it }
    // The user name and the password that can precede the host are case-sensitive.
    val hostStart = address.lastIndexOf('@', hostEnd - 1).let { if (it < schemeEnd) schemeEnd else it + 1 }
    return address.substring(0, schemeEnd).lowercase() +
        address.substring(schemeEnd, hostStart) +
        (address.substring(hostStart, hostEnd).lowercase() + address.substring(hostEnd)).trimEnd('/')
}

/**
 * Returns what to save in place of [sameAddress], the saved bookmarks that have the address of [draft]:
 * only the title changes. There can be several, as the versions before 1.2 accepted duplicates.
 */
fun replaceSaved(sameAddress: List<Bookmark>, draft: BookmarkDraft): BookmarkDraft =
    draft.copy(
        address = sameAddress.maxByOrNull(Bookmark::id)?.address ?: draft.address,
        isFavorite = sameAddress.any(Bookmark::isFavorite),
    )

/**
 * Returns the bookmarks that give way when [deletion] is undone, so that its address stays saved once:
 * those saved with this address since. Older ones are duplicates that were there before, and stay.
 */
fun replacedByUndo(bookmarks: List<Bookmark>, deletion: Deletion): List<Bookmark> =
    bookmarks.filter {
        it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address)
    }

/**
 * Returns the bookmarks to show, in order: those matching [search] unless it is blank,
 * the favorites first, the newest first among the favorites and among the others.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter { search.isBlank() || it.contains(search) }
        .sortedWith(compareByDescending(Bookmark::isFavorite).thenByDescending(Bookmark::id))

private fun Bookmark.contains(search: String): Boolean =
    title.contains(search, ignoreCase = true) || address.contains(search, ignoreCase = true)

/** Returns the first web address of [text], without the punctuation of the sentence around it. */
fun findFirstAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutClosingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutClosingPunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val last = address[end - 1]
        val opening = BRACKETS[last]
        val isPunctuation = if (opening == null) {
            last in CLOSING_PUNCTUATION
        } else {
            // A bracket opened inside the address belongs to it, as in /wiki/Kotlin_(language).
            val candidate = address.substring(0, end)
            candidate.count { it == last } > candidate.count { it == opening }
        }
        if (!isPunctuation) break
        end--
    }
    return address.substring(0, end)
}
