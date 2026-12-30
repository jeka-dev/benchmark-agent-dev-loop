package com.example.bookmarks

/** What the user enters, once checked and trimmed: see [validDraft]. */
data class Draft(val title: String, val address: String)

/** The bookmark to save for the content of the two fields, or null when it is not valid. */
fun validDraft(title: String, address: String): Draft? {
    val draft = Draft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean {
    val scheme = SCHEMES.firstOrNull { address.startsWith(it, ignoreCase = true) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/**
 * Whether two valid addresses are the same one: the case of their scheme and of their host is
 * ignored, and so is a slash at their end.
 */
fun isSameAddress(first: String, second: String): Boolean = comparable(first) == comparable(second)

private fun comparable(address: String): String {
    val authorityStart = address.indexOf("://") + 3
    val authorityEnd = address.indexOfAny(charArrayOf('/', '?', '#'), authorityStart)
        .let { if (it < 0) address.length else it }
    // The host comes after the user and the password, if any, whose case matters.
    val hostStart = address.lastIndexOf('@', authorityEnd - 1)
        .let { if (it < authorityStart) authorityStart else it + 1 }
    return address.substring(0, authorityStart).lowercase() +
        address.substring(authorityStart, hostStart) +
        address.substring(hostStart, authorityEnd).lowercase() +
        address.substring(authorityEnd).trimEnd('/')
}

/** What saving a draft does: a bookmark is added in the place of the [replaced] ones. */
data class Saving(
    val title: String,
    val address: String,
    val favorite: Boolean,
    val replaced: List<Bookmark>,
)

/**
 * An address already in the bookmarks only gets a new title. It may be there several times, when
 * saved by a version of the application which accepted that: a single one remains then.
 */
fun savingOf(draft: Draft, bookmarks: List<Bookmark>): Saving {
    val replaced = bookmarks.filter { isSameAddress(it.address, draft.address) }
    return Saving(
        title = draft.title,
        address = replaced.maxByOrNull { it.id }?.address ?: draft.address,
        favorite = replaced.any { it.favorite },
        replaced = replaced,
    )
}

/**
 * The first web address of a text, or null when it has none. The punctuation of the sentence
 * around the address is left out.
 */
fun firstWebAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull { isValidAddress(it) }

/** A deletion which can be undone. [newestId] is the one of the newest bookmark at that time. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

fun deletionOf(bookmark: Bookmark, bookmarks: List<Bookmark>) =
    Deletion(bookmark, newestId = bookmarks.maxOf { it.id })

/**
 * The bookmarks to remove when a deletion is undone: the one of the same address, if it was saved
 * again since then. The older ones were already there together with the deleted one, and stay.
 */
fun replacedByUndo(deletion: Deletion, bookmarks: List<Bookmark>): List<Bookmark> =
    bookmarks.filter {
        it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address)
    }

/**
 * The bookmarks to show, in their order: the favorites first, then the others, the newest first in
 * both groups. Only those whose title or address contains the search, unless it is blank.
 */
fun shownBookmarks(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

private fun withoutTrailingPunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val last = address[end - 1]
        val opening = BRACKETS[last]
        val isPunctuation = if (opening == null) {
            last in TRAILING_PUNCTUATION
        } else {
            // A closing bracket belongs to the address when it is opened there: /wiki/Kotlin_(island)
            val kept = address.substring(0, end)
            kept.count { it == last } > kept.count { it == opening }
        }
        if (!isPunctuation) break
        end--
    }
    return address.substring(0, end)
}

private val SCHEMES = listOf("http://", "https://")
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"“”«»]+""", RegexOption.IGNORE_CASE)
private const val TRAILING_PUNCTUATION = ".,;:!?'’…。，、；：！？"
private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{', '）' to '（', '」' to '「')
