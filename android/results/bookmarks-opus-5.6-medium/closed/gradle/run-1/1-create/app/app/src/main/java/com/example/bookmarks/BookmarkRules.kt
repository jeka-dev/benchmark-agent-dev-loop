package com.example.bookmarks

/** What the user wants to keep, once checked and cleaned. */
data class NewBookmark(val title: String, val address: String)

private val validAddress = Regex("""https?://[^\s\p{Z}]+""")

// In a text, an address also ends at the delimiters which commonly surround it.
private val addressInText = Regex("""https?://[^\s\p{Z}<>"]+""")

private const val TRAILING_PUNCTUATION = ".,;:!?'"
private val brackets = mapOf(')' to '(', ']' to '[', '}' to '{')

fun isValidAddress(address: String): Boolean = validAddress.matches(address)

/** Returns the bookmark to keep, without surrounding spaces, or null when the input is not valid. */
fun newBookmarkOrNull(title: String, address: String): NewBookmark? {
    val bookmark = NewBookmark(title.trim(), address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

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
