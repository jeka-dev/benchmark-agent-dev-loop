package com.example.bookmarks

/** What the user asks to keep: always valid, and without surrounding spaces. */
data class BookmarkDraft(val title: String, val address: String)

private val ADDRESS = Regex("""(?i:https?)://[^\s\p{Z}]+""")

/** A web address inside a sentence, where quotes and angle brackets delimit it. */
private val ADDRESS_IN_TEXT = Regex("""(?<![A-Za-z0-9])(?i:https?)://[^\s\p{Z}<>"]+""")

fun isValidAddress(address: String): Boolean = ADDRESS.matches(address)

/** The bookmark made of what is in the fields, or null when it is not valid. */
fun bookmarkDraftOf(title: String, address: String): BookmarkDraft? {
    val draft = BookmarkDraft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/** Whether two valid addresses only differ by the case of the scheme and host, or by a final `/`. */
fun isSameAddress(one: String, other: String): Boolean = addressKey(one) == addressKey(other)

private fun addressKey(address: String): String {
    val hostAndRest = address.substringAfter("://")
    val authority = hostAndRest.takeWhile { it !in "/?#" }
    // The case matters in what may come before the host: `user:password@`.
    val host = authority.substringAfterLast('@')
    val key = authority.removeSuffix(host) + host.lowercase() + hostAndRest.drop(authority.length)
    return address.substringBefore("://").lowercase() + "://" + key.trimEnd('/')
}

/** What to write for a draft: a bookmark, in place of those which have the ids [replacedIds]. */
data class BookmarkToWrite(
    val title: String,
    val address: String,
    val isFavorite: Boolean,
    val replacedIds: List<Long>,
)

/**
 * Saves an address once: the bookmark which already has it only changes its title.
 *
 * There may be several of them, saved by the versions which allowed it. They become one,
 * which is a favorite if any of them was.
 */
fun bookmarkToWrite(draft: BookmarkDraft, bookmarks: List<Bookmark>): BookmarkToWrite {
    val same = bookmarks.filter { isSameAddress(it.address, draft.address) }
    return BookmarkToWrite(
        title = draft.title,
        address = same.maxByOrNull(Bookmark::id)?.address ?: draft.address,
        isFavorite = same.any(Bookmark::isFavorite),
        replacedIds = same.map(Bookmark::id),
    )
}

/** A deletion which can be undone. [newestId] is the id of the newest bookmark at that time. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

/**
 * The ids of the bookmarks which leave their place to the one that comes back.
 *
 * An address is saved once: these are the ones saved with the same address since the
 * deletion. Those which were already beside the deleted one stay.
 */
fun idsReplacedByUndo(deletion: Deletion, bookmarks: List<Bookmark>): List<Long> =
    bookmarks
        .filter { it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address) }
        .map(Bookmark::id)

/**
 * The bookmarks to show for what is typed in the search field: the favorites, then the
 * others, the newest first in both groups. A blank [search] keeps them all.
 */
fun shownBookmarks(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending(Bookmark::isFavorite).thenByDescending(Bookmark::id))

/** The first web address of [text], without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val kept = address.substring(0, end)
        val isPunctuation = when (kept.last()) {
            '.', ',', ';', ':', '!', '?', '\'' -> true
            // A closing bracket belongs to the address when it was opened there.
            ')' -> kept.count { it == ')' } > kept.count { it == '(' }
            ']' -> kept.count { it == ']' } > kept.count { it == '[' }
            else -> false
        }
        if (!isPunctuation) return kept
        end--
    }
    return ""
}
