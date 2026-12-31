package com.example.bookmarks

/** What the user typed, or what another application shared. */
data class Draft(val title: String, val address: String)

private val WEB_ADDRESS = Regex("""https?://[^\s\p{Z}]+""")

private const val CLOSING_PUNCTUATION = ".,;:!?'\"<>»”’…"

private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** An address is http:// or https://, followed by at least one character, without any space. */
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
