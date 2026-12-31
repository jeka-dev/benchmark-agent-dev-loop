package com.example.bookmarks

/** What the user typed, or what another application gave. */
data class Draft(val title: String, val address: String)

private val WEB_ADDRESS = Regex("""(?i:https?)://[^\s\p{Z}]+""")

private const val CLOSING_PUNCTUATION = ".,;:!?'\"<>»”’…"

private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** An address is http:// or https://, in any case, followed by at least one character, without any space. */
fun isValidAddress(address: String): Boolean = WEB_ADDRESS.matches(address)

/** The bookmark to save, without its surrounding spaces, or null when it is not valid. */
fun validBookmark(title: String, address: String): Draft? =
    Draft(title.trim(), address.trim())
        .takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

/** What the fields hold when another application shares a text. */
fun draftOfSharedText(text: String?, subject: String?): Draft =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

/** The first web address of the text, without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    WEB_ADDRESS.findAll(text)
        .map { withoutClosingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutClosingPunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val last = address[end - 1]
        val opening = BRACKETS[last]
        // A closing bracket belongs to the address when it is opened there, as in /wiki/Kotlin_(language)
        val isAround = if (opening == null) {
            last in CLOSING_PUNCTUATION
        } else {
            val kept = address.substring(0, end)
            kept.count { it == last } > kept.count { it == opening }
        }
        if (!isAround) break
        end--
    }
    return address.substring(0, end)
}

/** The favorites, then the others, the newest first in both groups. A search that is not blank keeps those that contain it. */
fun bookmarksToShow(bookmarks: List<Bookmark>, search: String): List<Bookmark> =
    bookmarks
        .filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.address.contains(search, ignoreCase = true)
        }
        .sortedWith(compareByDescending<Bookmark> { it.isFavorite }.thenByDescending { it.id })

/** What the fields hold when another application opens a link bookmarks://add, from its decoded parameters. */
fun draftOfLink(title: String?, url: String?): Draft = Draft(title.orEmpty(), url.orEmpty())

/** Whether the addresses only differ by the case of http and of the host, or by a / at the end. */
fun isSameAddress(one: String, other: String): Boolean = comparableAddress(one) == comparableAddress(other)

private fun comparableAddress(address: String): String {
    val scheme = address.substringBefore("://")
    val afterScheme = address.substringAfter("://")
    val authority = afterScheme.takeWhile { it !in "/?#" }
    val rest = afterScheme.substring(authority.length)
    // The user and the password that may come before the host depend on the case
    val hostStart = authority.lastIndexOf('@') + 1
    val host = authority.substring(hostStart).lowercase()
    return scheme.lowercase() + "://" + authority.substring(0, hostStart) + host + rest.trimEnd('/')
}

/**
 * The bookmark to add in place of [replaced], those that already have the address of [draft]. It only takes the title of
 * the draft when there are some. There may be several: the first versions accepted the same address many times.
 */
fun bookmarkReplacing(replaced: List<Bookmark>, draft: Draft): Bookmark =
    Bookmark(
        title = draft.title,
        address = replaced.maxByOrNull { it.id }?.address ?: draft.address,
        isFavorite = replaced.any { it.isFavorite },
    )

/** The deletions that can still be undone once [address] is saved: not the one of this address, which is in the list again. */
fun undoableAfterSaving(address: String, deleted: List<Bookmark>): List<Bookmark> =
    deleted.filterNot { isSameAddress(it.address, address) }
