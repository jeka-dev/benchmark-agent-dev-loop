package com.example.bookmarks

/** What the user enters, or what another application shares or puts in a link. */
data class BookmarkDraft(val title: String, val address: String)

private val WEB_ADDRESS = Regex("""https?://[^\s\p{Z}<>"]+""", RegexOption.IGNORE_CASE)

private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

private const val TRAILING_PUNCTUATION = ".,;:!?'"

fun isValidAddress(address: String): Boolean {
    val scheme = SCHEME.find(address)?.value ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** Whether both addresses only differ by the case of `http` and of the host, or by a `/` at the end. */
fun isSameAddress(one: String, other: String): Boolean = comparable(one) == comparable(other)

private fun comparable(address: String): String {
    val scheme = SCHEME.find(address)?.value ?: return address
    val rest = address.drop(scheme.length)
    val authority = rest.takeWhile { it !in "/?#" }
    // The user name that may come before the host keeps its case.
    val user = authority.substringBeforeLast('@', "")
    val host = authority.drop(user.length)
    return scheme.lowercase() + (user + host.lowercase() + rest.drop(authority.length)).trimEnd('/')
}

/**
 * The bookmark that takes the place of [same], those already saved with the address of [draft]. Usually there is one at
 * most, but the versions before 1.2.0 could save an address many times.
 */
fun bookmarkToSave(draft: BookmarkDraft, same: List<Bookmark>) = Bookmark(
    title = draft.title,
    address = same.maxByOrNull { it.id }?.address ?: draft.address,
    favorite = same.any { it.favorite },
)

/** The bookmark to save, without leading and trailing spaces, or `null` when it is invalid. */
fun validBookmark(title: String, address: String): BookmarkDraft? =
    BookmarkDraft(title.trim(), address.trim())
        .takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

/** A [bookmark] deleted when [newestId] was the id of the newest one. */
data class Deletion(val bookmark: Bookmark, val newestId: Long)

/**
 * Those of the [current] bookmarks that give their place back to the deleted one when it returns: an address is saved
 * once, and it may have been saved again since the deletion. The older duplicates were already there, and stay.
 */
fun replacedByUndo(deletion: Deletion, current: List<Bookmark>): List<Bookmark> =
    current.filter { it.id > deletion.newestId && isSameAddress(it.address, deletion.bookmark.address) }

/**
 * The bookmarks to show: those whose title or address contains [search], whatever the case, or all of them when it is
 * blank. The favorites come first, and the newest first among the favorites and among the others.
 */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

/** What to propose to the user when another application shares [text], with an optional [subject]. */
fun draftFromSharedText(text: String?, subject: String?) = BookmarkDraft(
    title = subject.orEmpty().trim(),
    address = firstWebAddress(text.orEmpty()).orEmpty(),
)

/** The first web address of [text], without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    WEB_ADDRESS.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty() && (
            result.last() in TRAILING_PUNCTUATION ||
                result.endsWithUnopened('(', ')') ||
                result.endsWithUnopened('[', ']')
            )
    ) {
        result = result.dropLast(1)
    }
    return result
}

/** A closing bracket belongs to the address only if the address also opens it: `/wiki/Kotlin_(language)`. */
private fun String.endsWithUnopened(open: Char, close: Char): Boolean =
    last() == close && count { it == close } > count { it == open }
