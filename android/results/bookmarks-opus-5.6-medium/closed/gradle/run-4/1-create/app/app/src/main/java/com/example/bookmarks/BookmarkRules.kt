package com.example.bookmarks

/** What the user typed, once accepted: both values are trimmed and valid. */
data class BookmarkDraft(val title: String, val address: String)

private val SCHEMES = listOf("http://", "https://")

/** `<`, `>` and `"` never belong to an address: they delimit it in a text. */
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""")

private const val CLOSING_PUNCTUATION = ".,;:!?'…。，、；：！？»”’）」』】"
private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it) && address.length > it.length } &&
        address.none(Char::isWhitespace)

/** Returns the bookmark to save, or null when the title or the address is not acceptable. */
fun validateBookmark(title: String, address: String): BookmarkDraft? {
    val draft = BookmarkDraft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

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
