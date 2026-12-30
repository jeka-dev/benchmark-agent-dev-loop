package com.example.bookmarks

/** What the two fields hold before a bookmark is saved. */
data class Draft(val title: String, val address: String)

private const val WEB_SCHEME = "(?i:https?)://"
private const val NOT_A_SPACE = "[^\\s\\p{Z}]"

private val webAddress = Regex("$WEB_SCHEME$NOT_A_SPACE+")

private const val CLOSING_PUNCTUATION = ".,;:!?'\">»”’…"
private val brackets = mapOf(')' to '(', ']' to '[', '}' to '{')

fun isValidAddress(address: String): Boolean = webAddress.matches(address)

/** The bookmark to save for the content of the fields, or `null` when it is not valid. */
fun bookmarkOf(title: String, address: String): Bookmark? {
    val bookmark = Bookmark(title = title.trim(), address = address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/**
 * What two addresses have in common when they are the same: they may differ by the case of the scheme and of the host,
 * and by the `/` at the end.
 */
fun addressKey(address: String): String {
    val hostStart = address.indexOf("://") + 3
    val hostEnd = address.indexOfAny(charArrayOf('/', '?', '#'), hostStart).let { if (it < 0) address.length else it }
    // The case matters in the "user:password@" that may come before the host.
    val userEnd = address.lastIndexOf('@', hostEnd - 1).let { if (it < hostStart) hostStart else it + 1 }
    return (address.substring(0, hostStart).lowercase() +
        address.substring(hostStart, userEnd) +
        address.substring(userEnd, hostEnd).lowercase() +
        address.substring(hostEnd)).trimEnd('/')
}

/** The bookmarks of [bookmarks] that have the same address as [bookmark]. */
fun withSameAddress(bookmark: Bookmark, bookmarks: List<Bookmark>): List<Bookmark> {
    val key = addressKey(bookmark.address)
    return bookmarks.filter { addressKey(it.address) == key }
}

/**
 * The bookmark that takes the place of [same], those already saved with the address of [bookmark]: only the title changes.
 * There can be several of them, as the first versions of the application accepted it.
 */
fun replacementOf(same: List<Bookmark>, bookmark: Bookmark): Bookmark {
    val newest = same.maxByOrNull { it.id } ?: return bookmark
    return bookmark.copy(address = newest.address, favorite = same.any { it.favorite })
}

/** The bookmarks to show: the favorites first, and the newest first among them and among the others. */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

/** What to put in the fields when another application shares [text], with an optional [subject]. */
fun draftOfSharedText(text: String?, subject: String?) =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

/** The first web address of [text], without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    webAddress.findAll(text)
        .map { withoutClosingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutClosingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val opening = brackets[last]
        // A bracket opened inside the address belongs to it, as in .../wiki/Kotlin_(language)
        val removable =
            if (opening == null) last in CLOSING_PUNCTUATION
            else result.count { it == last } > result.count { it == opening }
        if (!removable) break
        result = result.dropLast(1)
    }
    return result
}
